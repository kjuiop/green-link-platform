package com.greenlink.shopcore.domain.point.model;

import java.time.LocalDateTime;

/**
 * 포인트 거래 한 줄. amount 는 부호 있는 금액(+적립·지급, −사용·소멸·차감), balanceAfter 는 거래 후 잔액.
 * 주문 거래만 orderId·orderNo, 관리자 조정만 adminId·adminName 이 있다.
 */
public record PointTransaction(Long id, Long brandId, Long customerId, PointTransactionType type, long amount,
                               long balanceAfter, Long orderId, String orderNo, String reason, Long adminId,
                               String adminName, LocalDateTime createdAt) {

    public static PointTransaction earn(Long brandId, Long customerId, long amount, long balanceAfter, Long orderId,
                                        String orderNo, LocalDateTime now) {
        return new PointTransaction(null, brandId, customerId, PointTransactionType.EARN, amount, balanceAfter, orderId,
            orderNo, null, null, null, now);
    }

    public static PointTransaction expire(Long brandId, Long customerId, long amount, String reason, LocalDateTime now) {
        return new PointTransaction(null, brandId, customerId, PointTransactionType.EXPIRE, -amount, 0, null, null, reason,
            null, null, now);
    }

    public static PointTransaction adjust(Long brandId, Long customerId, long delta, long balanceAfter, String reason,
                                          Long adminId, String adminName, LocalDateTime now) {
        return new PointTransaction(null, brandId, customerId, PointTransactionType.ADJUST, delta, balanceAfter, null,
            null, reason, adminId, adminName, now);
    }
}
