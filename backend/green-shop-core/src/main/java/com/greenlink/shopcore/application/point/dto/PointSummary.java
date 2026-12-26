package com.greenlink.shopcore.application.point.dto;

import com.greenlink.shopcore.domain.point.model.PointTransaction;

import java.util.List;

/** 잔액·적립 예정(결제됐고 배송 전인 회원 주문, 원장 밖 계산)·최근 내역 */
public record PointSummary(long balance, long pending, List<PointTransaction> items, Totals totals) {

    public PointSummary(long balance, long pending, List<PointTransaction> items) {
        this(balance, pending, items, null);
    }

    /**
     * 고객 누적(#1207, 관리자 화면): 적립(+)·사용·취소·환수·관리자 조정. 사용·취소는 양수로 나타낸다.
     * 적립 = 배송완료 적립 + 판매주문 적립 + 증가 조정, 취소·환수 = 판매주문 취소 + 감소 조정 + 소멸
     */
    public record Totals(long earned, long used, long cancelled, long adjusted) {}
}
