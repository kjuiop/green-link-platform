package com.greenlink.shopcore.domain.point.model;

/** 포인트 거래 유형. USE·USE_CANCEL 은 결제 연동 때 쓴다. */
public enum PointTransactionType {
    /** 배송 완료 적립(+) */
    EARN,
    /** 결제에 사용(−) */
    USE,
    /** 사용한 주문 환불로 복구(+) */
    USE_CANCEL,
    /** 탈퇴 등으로 소멸(−) */
    EXPIRE,
    /** 관리자 지급(+)·차감(−) */
    ADJUST
}
