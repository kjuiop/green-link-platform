package com.greenlink.shopcore.domain.order.model;

/** 직원이 고객 주문 상태를 바꾸는 동작(#1091). 규칙은 {@link ShopOrder#changeStatus} */
public enum ShopOrderStatusChange {
    /** 접수 → 보류 */
    HOLD,
    /** 보류 → 접수 */
    RESUME,
    /** 접수 → 완료 */
    COMPLETE,
    /** 접수·보류 → 취소(미발주만) */
    CANCEL
}
