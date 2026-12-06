package com.greenlink.shopcore.domain.order.model;

/** 고객 화면(wreath) 진행 단계. 문구는 화면에서 정한다. */
public enum CustomerProgress {
    PAYMENT_PENDING,
    EXPIRED,
    /** 결제 완료 · 꽃집에 전달 중 */
    PAID,
    /** 꽃집이 주문을 확인하고 있어요 */
    WAITING,
    /** 꽃집이 준비하고 있어요 */
    PREPARING,
    /** 배송이 끝났어요 */
    DELIVERED,
    /** 확인 중이에요, 곧 연락드릴게요 (발주 실패·거절·취소) */
    CHECKING
}
