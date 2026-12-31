package com.greenlink.shopcore.application.point.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.point.model.PointPolicy;
import com.greenlink.shopcore.domain.point.model.PointTransaction;
import com.greenlink.shopcore.domain.point.port.ShopPointRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 포인트 잔액 변경과 거래 기록을 한 트랜잭션으로 묶는다(호출자 트랜잭션이 있으면 참여).
 * 잔액은 조건부 원자 갱신, 같은 주문 적립은 (order_id, type) 유니크로 한 번만.
 */
@Component
public class ShopPointLedger {

    private static final Logger log = LoggerFactory.getLogger(ShopPointLedger.class);
    static final int REASON_MAX = 200;
    static final int EXPIRE_RETRY = 3;

    private final ShopPointRepository pointRepository;
    private final ShopCustomerRepository customerRepository;

    private final AuditRecorder audit;

    public ShopPointLedger(ShopPointRepository pointRepository, ShopCustomerRepository customerRepository,
                           AuditRecorder audit) {
        this.pointRepository = pointRepository;
        this.customerRepository = customerRepository;
        this.audit = audit;
    }

    /**
     * 배송 완료 적립: 주문 고객이 지금 회원이면 결제 금액의 5%. 비회원·0원·이미 적립이면 아무것도 하지 않는다.
     * 동시에 두 번 들어오면 유니크 충돌로 늦은 쪽 트랜잭션이 되돌아간다(먼저 적립된 쪽이 남음).
     */
    @Transactional
    public void earnForDelivery(ShopOrder order, LocalDateTime now) {
        // 직원 접수 판매주문은 고객·상품 적립률로 전액 입금 때 적립(#1207, OrderPointSync) — 여기는 AI flower(PG) 주문만
        if (order.getCustomerId() == null || order.getIntake() == null
            || order.getIntake().channel() != com.greenlink.shopcore.domain.order.model.OrderChannel.AI_FLOWER) {
            return;
        }
        long points = PointPolicy.earnFor(order.getTotalAmount());
        if (points <= 0 || pointRepository.existsEarn(order.getId())) {
            return;
        }
        boolean member = customerRepository.findByIdAndBrandId(order.getCustomerId(), order.getBrandId())
            .map(ShopCustomer::isMember).orElse(false);
        if (!member) {
            return;
        }
        long balance = pointRepository.increase(order.getCustomerId(), points);
        pointRepository.append(PointTransaction.earn(order.getBrandId(), order.getCustomerId(), points, balance,
            order.getId(), order.getOrderNo(), now));
        log.info("shop.point.earned orderNo={} customerId={} points={}", order.getOrderNo(), order.getCustomerId(), points);
    }

    /** 잔액을 모두 소멸(탈퇴). 잔액이 없으면 기록하지 않는다. 그 사이 잔액이 바뀌면 다시 읽어 소멸한다. */
    @Transactional
    public void expireAll(ShopCustomer customer, String reason, LocalDateTime now) {
        for (int i = 0; i < EXPIRE_RETRY; i++) {
            long balance = pointRepository.balanceOf(customer.getId());
            if (balance <= 0) {
                return;
            }
            if (pointRepository.decrease(customer.getId(), balance).isPresent()) {
                pointRepository.append(
                    PointTransaction.expire(customer.getBrandId(), customer.getId(), balance, reason, now));
                return;
            }
        }
        throw new IllegalStateException("포인트 소멸 재시도 초과 customerId=" + customer.getId());
    }

    /**
     * 관리자 지급(+)·차감(−). 회원·비회원(직원 등록 고객) 모두, 브랜드 접근 권한이 있는 관리자 전 역할(#1211).
     * 사유 1~200자, 차감은 잔액 안에서, 감사 로그(고객 정보 수정)에 금액·사유를 남긴다.
     */
    @Transactional
    public PointTransaction adjust(ShopCustomer customer, long delta, String reason, Long adminId, String adminName,
                                   Long companyId, LocalDateTime now) {
        String trimmed = reason == null ? "" : reason.strip();
        if (delta == 0 || trimmed.isEmpty() || trimmed.length() > REASON_MAX) {
            throw new ShopBusinessException(ShopErrorCode.POINT_ADJUST_INVALID);
        }
        long balance = delta > 0
            ? pointRepository.increase(customer.getId(), delta)
            : pointRepository.decrease(customer.getId(), -delta)
                .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.POINT_INSUFFICIENT));
        PointTransaction saved = pointRepository.append(PointTransaction.adjust(customer.getBrandId(), customer.getId(),
            delta, balance, trimmed, adminId, adminName, now));
        audit.record(AuditEntry.of(AuditAction.CUSTOMER_UPDATE, companyId, customer.getBrandId(), "CUSTOMER",
            customer.getId(), "포인트 " + (delta > 0 ? "지급 " : "차감 ") + Math.abs(delta) + "P (잔액 " + balance + "P) · "
                + trimmed));
        return saved;
    }

    /**
     * 예전 프로그램 적립포인트 이관(#1220, 엑셀 가져오기). 고객 번호당 한 번 — 이미 이관했으면 false.
     * 가져오기 묶음 트랜잭션에 합류한다. 감사 로그는 묶음 단위로 가져오기가 남긴다.
     */
    @Transactional
    public boolean importGrant(ShopCustomer customer, long points, Long adminId, String adminName, LocalDateTime now) {
        if (points <= 0 || pointRepository.existsDedupKey(PointTransaction.importKey(customer.getBrandId(),
            customer.getPhone()))) {
            return false;
        }
        long balance = pointRepository.increase(customer.getId(), points);
        pointRepository.append(PointTransaction.imported(customer.getBrandId(), customer.getId(), points, balance,
            customer.getPhone(), adminId, adminName, now));
        return true;
    }

    /** 휴대폰 번호 변경으로 비회원 기록을 회원에 합칠 때: 거래 내역과 잔액을 옮긴다(비회원은 보통 0). */
    @Transactional
    public void mergeGuest(Long brandId, Long guestId, Long memberId) {
        pointRepository.moveTransactions(brandId, guestId, memberId);
        long guestBalance = pointRepository.balanceOf(guestId);
        if (guestBalance > 0 && pointRepository.decrease(guestId, guestBalance).isPresent()) {
            pointRepository.increase(memberId, guestBalance);
        }
    }
}
