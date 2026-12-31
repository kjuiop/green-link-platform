package com.greenlink.shopcore.domain.point.model;

import java.time.LocalDateTime;

/**
 * 포인트 거래 한 줄. amount 는 부호 있는 금액(+적립·지급, −사용·소멸·차감), balanceAfter 는 거래 후 잔액.
 * 주문 거래만 orderId·orderNo, 관리자 조정만 adminId·adminName 이 있다.
 * 판매주문 적립(#1207, ORDER_*)은 한 주문에 여러 줄(적립·취소·조정)이라 orderId 대신 refOrderId 에 주문을 두고,
 * dedupKey(주문별 순번) 유일 제약으로 같은 변화를 두 번 쌓지 않는다.
 */
public record PointTransaction(Long id, Long brandId, Long customerId, PointTransactionType type, long amount,
                               long balanceAfter, Long orderId, String orderNo, String reason, Long adminId,
                               String adminName, LocalDateTime createdAt, Long refOrderId, String dedupKey) {

    public PointTransaction(Long id, Long brandId, Long customerId, PointTransactionType type, long amount,
                            long balanceAfter, Long orderId, String orderNo, String reason, Long adminId,
                            String adminName, LocalDateTime createdAt) {
        this(id, brandId, customerId, type, amount, balanceAfter, orderId, orderNo, reason, adminId, adminName,
            createdAt, null, null);
    }

    /** 판매주문 적립·취소·조정(#1207). 처리자는 그 변화를 일으킨 직원(입금·주문 처리자), 자동이면 null */
    public static PointTransaction order(Long brandId, Long customerId, PointTransactionType type, long delta,
                                         long balanceAfter, Long orderId, String orderNo, int seq, String reason,
                                         LocalDateTime now) {
        return new PointTransaction(null, brandId, customerId, type, delta, balanceAfter, null, orderNo, reason, null,
            null, now, orderId, "ORDER:" + orderId + ":" + seq);
    }

    public static PointTransaction earn(Long brandId, Long customerId, long amount, long balanceAfter, Long orderId,
                                        String orderNo, LocalDateTime now) {
        return new PointTransaction(null, brandId, customerId, PointTransactionType.EARN, amount, balanceAfter, orderId,
            orderNo, null, null, null, now);
    }

    public static PointTransaction expire(Long brandId, Long customerId, long amount, String reason, LocalDateTime now) {
        return new PointTransaction(null, brandId, customerId, PointTransactionType.EXPIRE, -amount, 0, null, null, reason,
            null, null, now);
    }

    /** 예전 프로그램 적립포인트 이관(#1220). 고객 번호당 한 번(dedupKey) */
    public static PointTransaction imported(Long brandId, Long customerId, long amount, long balanceAfter,
                                            String phone, Long adminId, String adminName, LocalDateTime now) {
        return new PointTransaction(null, brandId, customerId, PointTransactionType.ADJUST, amount, balanceAfter, null,
            null, IMPORT_REASON, adminId, adminName, now, null, importKey(brandId, phone));
    }

    public static final String IMPORT_REASON = "예전 프로그램 적립포인트 이관";

    public static String importKey(Long brandId, String phone) {
        return "IMPORT:" + brandId + ":" + phone;
    }

    public static PointTransaction adjust(Long brandId, Long customerId, long delta, long balanceAfter, String reason,
                                          Long adminId, String adminName, LocalDateTime now) {
        return new PointTransaction(null, brandId, customerId, PointTransactionType.ADJUST, delta, balanceAfter, null,
            null, reason, adminId, adminName, now);
    }
}
