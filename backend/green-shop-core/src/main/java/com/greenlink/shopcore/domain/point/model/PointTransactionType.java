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
    ADJUST,
    /** 샵어드민 판매주문 전액 입금 적립(+, #1207) */
    ORDER_EARN,
    /** 판매주문 적립 취소·환수(−, 주문 취소·입금 취소로 미수) */
    ORDER_EARN_CANCEL,
    /** 판매주문 적립 차액 조정(±, 적립 뒤 금액 수정·부분 해제) */
    ORDER_EARN_ADJUST
}
