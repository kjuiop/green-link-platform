package com.greenlink.shopcore.application.evidence.service;

import com.greenlink.shopcore.application.auth.dto.AccountProfile;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.evidence.usecase.ShopOrderEvidenceUseCase;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.evidence.model.EvidenceIssue;
import com.greenlink.shopcore.domain.evidence.model.EvidenceStatus;
import com.greenlink.shopcore.domain.evidence.model.EvidenceType;
import com.greenlink.shopcore.domain.evidence.model.OrderEvidence;
import com.greenlink.shopcore.domain.evidence.port.EvidenceIssueRepository;
import com.greenlink.shopcore.domain.evidence.port.OrderEvidenceRepository;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 주문 증빙처리(#1200). 처리자 이름은 온우림 계정 조회(외부 호출)라 트랜잭션 밖에서 읽고,
 * 저장·발행 기록·감사 로그는 {@link ShopOrderEvidenceWriter}(다른 빈) 한 트랜잭션으로.
 */
@Service
public class ShopOrderEvidenceService implements ShopOrderEvidenceUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderEvidenceService.class);

    private final BrandAccessUseCase brandAccess;
    private final ShopOrderRepository orderRepository;
    private final OrderEvidenceRepository evidenceRepository;
    private final EvidenceIssueRepository issueRepository;
    private final IdentityVerifier identityVerifier;
    private final ShopOrderEvidenceWriter writer;
    private final Clock clock;

    public ShopOrderEvidenceService(BrandAccessUseCase brandAccess, ShopOrderRepository orderRepository,
                                    OrderEvidenceRepository evidenceRepository, EvidenceIssueRepository issueRepository,
                                    IdentityVerifier identityVerifier, ShopOrderEvidenceWriter writer, Clock clock) {
        this.brandAccess = brandAccess;
        this.orderRepository = orderRepository;
        this.evidenceRepository = evidenceRepository;
        this.issueRepository = issueRepository;
        this.identityVerifier = identityVerifier;
        this.writer = writer;
        this.clock = clock;
    }

    @Override
    public EvidenceView get(ManagementActor actor, Long brandId, Long orderId) {
        ShopOrder order = load(actor, brandId, orderId);
        return view(actor, brandId, order);
    }

    @Override
    public EvidenceView markIssued(ManagementActor actor, Long brandId, Long orderId, EvidenceType type,
                                   String externalNo, String memo) {
        ShopOrder order = load(actor, brandId, orderId);
        requireNotCancelled(order);
        String name = adminName(actor.adminId());
        guard(() -> writer.markIssued(brandId, order, type, externalNo, memo, actor.adminId(), name, now()));
        return view(actor, brandId, order);
    }

    @Override
    public EvidenceView markNotRequired(ManagementActor actor, Long brandId, Long orderId, String reason) {
        ShopOrder order = load(actor, brandId, orderId);
        requireNotCancelled(order);
        String name = adminName(actor.adminId());
        guard(() -> writer.markNotRequired(brandId, order, reason, actor.adminId(), name, now()));
        return view(actor, brandId, order);
    }

    @Override
    public EvidenceView revert(ManagementActor actor, Long brandId, Long orderId, String reason) {
        if (!canRevert(actor)) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_EVIDENCE_REVERT_FORBIDDEN);
        }
        ShopOrder order = load(actor, brandId, orderId);
        if (EvidenceView.activeStatementNo(issueRepository.findAllByOrderId(brandId, orderId)) != null) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_EVIDENCE_IN_STATEMENT);
        }
        String name = adminName(actor.adminId());
        guard(() -> writer.revert(brandId, order, reason, actor.adminId(), name, now()));
        return view(actor, brandId, order);
    }

    @Override
    public Map<Long, EvidenceStatus> statuses(Long brandId, Collection<Long> orderIds) {
        return evidenceRepository.statusesOf(brandId, orderIds);
    }

    /** 되돌리기는 대표(파트너)·슈퍼관리자만 — 브랜드 관리자는 처리까지 */
    static boolean canRevert(ManagementActor actor) {
        return actor.role() == ShopRole.SUPER_ADMIN || actor.role() == ShopRole.PARTNER_ADMIN;
    }

    private ShopOrder load(ManagementActor actor, Long brandId, Long orderId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        return orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
    }

    private static void requireNotCancelled(ShopOrder order) {
        if (order.getOrderStatus() == ShopCustomerOrderStatus.CANCELLED) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_EVIDENCE_CANCELLED);
        }
    }

    private EvidenceView view(ManagementActor actor, Long brandId, ShopOrder order) {
        OrderEvidence evidence = evidenceRepository.findByOrderId(brandId, order.getId())
            .orElse(OrderEvidence.pending(brandId, order.getId()));
        List<EvidenceIssue> issues = issueRepository.findAllByOrderId(brandId, order.getId());
        return new EvidenceView(evidence, issues, canRevert(actor),
            order.getOrderStatus() == ShopCustomerOrderStatus.CANCELLED, EvidenceView.activeStatementNo(issues));
    }

    /** 동시에 두 사람이 처리하면(버전·유일 제약) 나중 사람은 '이미 바뀌었어요' */
    private static void guard(Supplier<?> work) {
        try {
            work.get();
        } catch (OptimisticLockingFailureException | DataIntegrityViolationException e) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_EVIDENCE_STATE);
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    /** 처리자 이름 스냅샷. 조회 실패는 이름 없이 기록(처리를 막지 않는다) */
    private String adminName(Long adminId) {
        if (adminId == null) {
            return null;
        }
        try {
            return identityVerifier.getAccounts(List.of(adminId)).stream().findFirst()
                .map(AccountProfile::name).orElse(null);
        } catch (RuntimeException e) {
            log.warn("증빙 처리자 이름 조회 실패 — 이름 없이 기록: adminId={}, {}", adminId, e.getMessage());
            return null;
        }
    }
}
