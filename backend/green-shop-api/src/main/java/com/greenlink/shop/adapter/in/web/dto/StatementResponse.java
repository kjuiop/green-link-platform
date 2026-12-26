package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.statement.dto.StatementListView;
import com.greenlink.shopcore.domain.statement.model.ShopStatement;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 고객·월의 월말 거래명세표(#1201). lockedOrders: 주문 id → 든 명세표 번호 */
public record StatementResponse(List<Statement> statements, Map<Long, String> lockedOrders, boolean canVoid) {

    public record Statement(Long id, String statementNo, String month, String status, int orderCount,
                            long totalAmount, String externalNo, String memo, LocalDateTime issuedAt,
                            String issuedByName, LocalDateTime deliveredAt, String deliveredByName,
                            LocalDateTime voidedAt, String voidedByName, String voidReason, boolean changed,
                            List<Line> lines) {}

    public record Line(Long orderId, String orderNo, long saleAmount, long currentSale, boolean cancelled,
                       boolean changed) {}

    public static StatementResponse from(StatementListView v) {
        return new StatementResponse(v.statements().stream().map(StatementResponse::statement).toList(),
            v.lockedOrders(), v.canVoid());
    }

    private static Statement statement(StatementListView.Statement st) {
        ShopStatement s = st.statement();
        return new Statement(s.getId(), s.getStatementNo(), s.getMonth().toString(), s.getStatus().name(),
            s.getOrderCount(), s.getTotalAmount(), s.getExternalNo(), s.getMemo(), s.getIssuedAt(),
            s.getIssuedByName(), s.getDeliveredAt(), s.getDeliveredByName(), s.getVoidedAt(), s.getVoidedByName(),
            s.getVoidReason(), st.changed(),
            st.lines().stream().map(l -> new Line(l.orderId(), l.orderNo(), l.saleAmount(), l.currentSale(),
                l.cancelled(), l.changed())).toList());
    }
}
