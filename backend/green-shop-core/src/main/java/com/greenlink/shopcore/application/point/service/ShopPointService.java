package com.greenlink.shopcore.application.point.service;

import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.customerauth.dto.CustomerToken;
import com.greenlink.shopcore.application.customerauth.service.CustomerTokenResolver;
import com.greenlink.shopcore.application.point.dto.PointSummary;
import com.greenlink.shopcore.application.point.usecase.CustomerPointUseCase;
import com.greenlink.shopcore.application.point.usecase.ShopPointManagementUseCase;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.point.model.PointPolicy;
import com.greenlink.shopcore.domain.point.port.ShopPointRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ShopPointService implements CustomerPointUseCase, ShopPointManagementUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopPointService.class);
    static final int MEMBER_HISTORY = 50;
    static final int ADMIN_HISTORY = 100;
    /** 적립 예정 계산에 보는 최근 주문 수 */
    static final int PENDING_ORDERS = 100;

    private final CustomerTokenResolver tokenResolver;
    private final ShopCustomerRepository customerRepository;
    private final ShopOrderRepository orderRepository;
    private final ShopPointRepository pointRepository;
    private final ShopPointLedger ledger;
    private final BrandAccessUseCase brandAccess;
    private final IdentityVerifier identityVerifier;
    private final Clock clock;

    @SuppressWarnings("java:S107")
    public ShopPointService(CustomerTokenResolver tokenResolver, ShopCustomerRepository customerRepository,
                            ShopOrderRepository orderRepository, ShopPointRepository pointRepository,
                            ShopPointLedger ledger, BrandAccessUseCase brandAccess, IdentityVerifier identityVerifier,
                            Clock clock) {
        this.tokenResolver = tokenResolver;
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
        this.pointRepository = pointRepository;
        this.ledger = ledger;
        this.brandAccess = brandAccess;
        this.identityVerifier = identityVerifier;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public PointSummary myPoints(String slug, CustomerToken token) {
        ShopCustomer member = tokenResolver.resolve(slug, token);
        LocalDateTime since = member.getAccount() == null ? null : member.getAccount().getJoinedAt();
        return new PointSummary(pointRepository.balanceOf(member.getId()), pending(member),
            pointRepository.findRecent(member.getBrandId(), member.getId(), since, MEMBER_HISTORY));
    }

    @Override
    @Transactional(readOnly = true)
    public PointSummary history(ManagementActor actor, Long brandId, Long customerId) {
        ShopCustomer customer = find(actor, brandId, customerId);
        return adminSummary(customer);
    }

    /** 트랜잭션 없음: 처리자 이름(온우림 계정)을 먼저 가져오고 원장 변경만 트랜잭션으로 한다. */
    @Override
    public PointSummary adjust(ManagementActor actor, Long brandId, Long customerId, long amount, String reason) {
        ShopCustomer customer = find(actor, brandId, customerId);
        ledger.adjust(customer, amount, reason, actor.adminId(), adminName(actor.adminId()), actor.companyId(),
            LocalDateTime.now(clock));
        return adminSummary(customer);
    }

    /** 결제됐고(발주 대기·발주 완료) 아직 배송 완료·거절·취소가 아닌 회원 주문의 적립 예정 합 */
    long pending(ShopCustomer member) {
        if (!member.isMember()) {
            return 0;
        }
        List<ShopOrder> orders = orderRepository.findRecentByCustomer(member.getBrandId(), member.getId(), PENDING_ORDERS);
        return orders.stream()
            .filter(o -> o.getIntake() != null
                && o.getIntake().channel() == com.greenlink.shopcore.domain.order.model.OrderChannel.AI_FLOWER)
            .filter(o -> o.getStatus() == ShopOrderStatus.PAID
                || (o.getStatus() == ShopOrderStatus.ORDERED && isOpen(o.getProgress())))
            .mapToLong(o -> PointPolicy.earnFor(o.getTotalAmount()))
            .sum();
    }

    /** 진행 중만 적립 예정(거절·취소는 빼고, 거절 후 재발주되면 다시 포함) */
    private static boolean isOpen(OnurimProgress progress) {
        return progress == null || progress.isOpen();
    }

    private PointSummary adminSummary(ShopCustomer customer) {
        return new PointSummary(pointRepository.balanceOf(customer.getId()), pending(customer),
            pointRepository.findRecent(customer.getBrandId(), customer.getId(), null, ADMIN_HISTORY),
            totals(pointRepository.totalsByType(customer.getBrandId(), customer.getId())));
    }

    /** 누적(#1207): 적립·사용·취소·환수·관리자 조정 — 사용·취소는 양수로 */
    static PointSummary.Totals totals(List<ShopPointRepository.TypeTotal> rows) {
        long earned = 0;
        long used = 0;
        long cancelled = 0;
        long adjusted = 0;
        for (ShopPointRepository.TypeTotal t : rows) {
            switch (t.type()) {
                case EARN, ORDER_EARN -> earned += t.sum();
                case ORDER_EARN_ADJUST -> {
                    if (t.positive()) {
                        earned += t.sum();
                    } else {
                        cancelled -= t.sum();
                    }
                }
                case ORDER_EARN_CANCEL, EXPIRE -> cancelled -= t.sum();
                case USE, USE_CANCEL -> used -= t.sum();
                case ADJUST -> adjusted += t.sum();
            }
        }
        return new PointSummary.Totals(earned, used, cancelled, adjusted);
    }

    private ShopCustomer find(ManagementActor actor, Long brandId, Long customerId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        return customerRepository.findByIdAndBrandId(customerId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND));
    }

    private String adminName(Long adminId) {
        try {
            return identityVerifier.getAccount(adminId).name();
        } catch (RuntimeException e) {
            log.warn("포인트 조정 처리자 이름 조회 실패, 이름 없이 저장합니다: {}", e.getMessage());
            return null;
        }
    }
}
