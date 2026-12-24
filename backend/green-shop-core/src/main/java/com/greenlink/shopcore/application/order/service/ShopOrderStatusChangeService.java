package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.audit.dto.OrderHistoryEntry;
import com.greenlink.shopcore.application.auth.dto.AccountProfile;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.usecase.ShopOrderStatusChangeUseCase;
import com.greenlink.shopcore.domain.audit.model.AuditLog;
import com.greenlink.shopcore.domain.audit.port.AuditLogRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatusChange;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 고객 주문 상태 변경·이력(#1091). 트랜잭션 없음:
 * 변경은 {@link ShopOrderStatusChangeWriter} 한 트랜잭션(커밋 때 나는 버전 충돌을 여기서 받아 바꾼다),
 * 이력은 이름이 온우림 계정 조회(외부 호출)라 저장소 조회 뒤에 따로 붙인다.
 */
@Service
public class ShopOrderStatusChangeService implements ShopOrderStatusChangeUseCase {

    static final int REASON_MAX = 100;
    static final int HISTORY_LIMIT = 50;
    private static final Logger log = LoggerFactory.getLogger(ShopOrderStatusChangeService.class);

    private final BrandAccessUseCase brandAccess;
    private final ShopOrderStatusChangeWriter writer;
    private final ShopOrderRepository orderRepository;
    private final AuditLogRepository auditLogRepository;
    private final IdentityVerifier identityVerifier;

    public ShopOrderStatusChangeService(BrandAccessUseCase brandAccess, ShopOrderStatusChangeWriter writer,
                                        ShopOrderRepository orderRepository, AuditLogRepository auditLogRepository,
                                        IdentityVerifier identityVerifier) {
        this.brandAccess = brandAccess;
        this.writer = writer;
        this.orderRepository = orderRepository;
        this.auditLogRepository = auditLogRepository;
        this.identityVerifier = identityVerifier;
    }

    @Override
    public ShopOrder change(ManagementActor actor, Long brandId, Long orderId, ShopOrderStatusChange change,
                            String reason) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        if (change == null) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_STATUS_CHANGE_NOT_ALLOWED);
        }
        String cleanReason = null;
        if (change == ShopOrderStatusChange.CANCEL) {
            cleanReason = reason == null ? "" : reason.strip();
            if (cleanReason.isEmpty() || cleanReason.length() > REASON_MAX) {
                throw new ShopBusinessException(ShopErrorCode.ORDER_CANCEL_REASON_REQUIRED);
            }
        }
        try {
            return writer.change(brandId, orderId, change, cleanReason);
        } catch (OptimisticLockingFailureException e) {
            // 다른 사람이 먼저 바꿨다 — 새로 불러와서 다시 보게 한다
            throw new ShopBusinessException(ShopErrorCode.ORDER_STATUS_CHANGE_NOT_ALLOWED);
        }
    }

    @Override
    public List<OrderHistoryEntry> history(ManagementActor actor, Long brandId, Long orderId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        List<AuditLog> logs = auditLogRepository.findByTarget(brandId, "ORDER", String.valueOf(orderId), HISTORY_LIMIT);
        Map<Long, String> names = names(logs.stream().map(AuditLog::actorAdminId).filter(Objects::nonNull)
            .distinct().toList());
        return logs.stream().map(l -> new OrderHistoryEntry(l.at(), l.action(),
            l.actorAdminId() == null ? null : names.get(l.actorAdminId()), l.summary())).toList();
    }

    /** 이름 조회 실패는 이름 없이 보여준다(이력을 막지 않는다) */
    private Map<Long, String> names(List<Long> adminIds) {
        if (adminIds.isEmpty()) {
            return Map.of();
        }
        try {
            return identityVerifier.getAccounts(adminIds).stream()
                .filter(p -> p.name() != null)
                .collect(Collectors.toMap(AccountProfile::adminId, AccountProfile::name, (a, b) -> a));
        } catch (RuntimeException e) {
            log.warn("주문 이력 이름 조회 실패 — 이름 없이: {}", e.getMessage());
            return Map.of();
        }
    }
}
