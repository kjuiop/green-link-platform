package com.greenlink.shopcore.application.statement.dto;

import com.greenlink.shopcore.domain.statement.model.ShopStatement;

import java.util.List;
import java.util.Map;

/**
 * 고객·월의 월말 거래명세표(#1201). lockedOrders: 유효한 명세표에 든 주문 → 명세표 번호(새 명세표에 넣을 수 없다).
 * canVoid: 취소 권한(대표·슈퍼).
 */
public record StatementListView(List<Statement> statements, Map<Long, String> lockedOrders, boolean canVoid) {

    /** changed: 발행 뒤 포함 주문이 취소됐거나 매출이 바뀜 → 명세표를 취소하고 다시 발행 */
    public record Statement(ShopStatement statement, List<Line> lines, boolean changed) {}

    /** saleAmount: 발행 당시, currentSale: 지금 장부 매출 */
    public record Line(Long orderId, String orderNo, long saleAmount, long currentSale, boolean cancelled) {
        public boolean changed() {
            return cancelled || currentSale != saleAmount;
        }
    }
}
