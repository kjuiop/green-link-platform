package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.point.dto.PointSummary;
import com.greenlink.shopcore.domain.point.model.PointTransaction;
import com.greenlink.shopcore.domain.point.model.PointTransactionType;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 포인트 잔액·적립 예정·내역. 고객 화면(member)에는 처리자를 넣지 않는다.
 * 사유는 소멸·관리자 조정만 있다.
 */
public record PointSummaryResponse(long balance, long pending, List<Item> items, Totals totals) {

    /** 관리자 화면 누적(#1207) — 고객 화면에는 null */
    public record Totals(long earned, long used, long cancelled, long adjusted) {}

    public record Item(Long id, PointTransactionType type, long amount, long balanceAfter, String orderNo, String reason,
                       String adminName, LocalDateTime createdAt) {}

    public static PointSummaryResponse forMember(PointSummary s) {
        return new PointSummaryResponse(s.balance(), s.pending(), s.items().stream()
            .map(t -> item(t, null)).toList(), null);
    }

    public static PointSummaryResponse forAdmin(PointSummary s) {
        return new PointSummaryResponse(s.balance(), s.pending(), s.items().stream()
            .map(t -> item(t, t.adminName())).toList(), s.totals() == null ? null
            : new Totals(s.totals().earned(), s.totals().used(), s.totals().cancelled(), s.totals().adjusted()));
    }

    private static Item item(PointTransaction t, String adminName) {
        return new Item(t.id(), t.type(), t.amount(), t.balanceAfter(), t.orderNo(), t.reason(), adminName, t.createdAt());
    }
}
