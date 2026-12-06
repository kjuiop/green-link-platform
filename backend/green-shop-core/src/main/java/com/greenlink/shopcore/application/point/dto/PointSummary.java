package com.greenlink.shopcore.application.point.dto;

import com.greenlink.shopcore.domain.point.model.PointTransaction;

import java.util.List;

/** 잔액·적립 예정(결제됐고 배송 전인 회원 주문, 원장 밖 계산)·최근 내역 */
public record PointSummary(long balance, long pending, List<PointTransaction> items) {
}
