package com.greenlink.shop.adapter.out.persistence.statement;

import com.greenlink.shopcore.domain.statement.model.StatementLine;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 거래명세표에 든 주문(#1201). active_order_id 는 유효할 때만 order_id, 명세표를 취소하면 null —
 * 유일 제약으로 같은 주문이 유효한 명세표 두 곳에 들어가는 것을 DB 에서도 막는다(MySQL 은 NULL 을 여러 개 허용).
 */
@Entity
@Table(name = "shop_statement_orders",
    uniqueConstraints = @UniqueConstraint(name = "uk_shop_statement_orders_active", columnNames = "active_order_id"),
    indexes = {
        @Index(name = "idx_shop_statement_orders_statement", columnList = "statement_id"),
        @Index(name = "idx_shop_statement_orders_order", columnList = "brand_id, order_id")})
public class ShopStatementLineJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "statement_id", nullable = false)
    private Long statementId;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "order_no", length = 40)
    private String orderNo;

    @Column(name = "sale_amount", nullable = false)
    private long saleAmount;

    @Column(name = "active_order_id")
    private Long activeOrderId;

    protected ShopStatementLineJpaEntity() {}

    static ShopStatementLineJpaEntity from(StatementLine l) {
        ShopStatementLineJpaEntity j = new ShopStatementLineJpaEntity();
        j.brandId = l.getBrandId();
        j.statementId = l.getStatementId();
        j.orderId = l.getOrderId();
        j.orderNo = l.getOrderNo();
        j.saleAmount = l.getSaleAmount();
        j.apply(l);
        return j;
    }

    void apply(StatementLine l) {
        activeOrderId = l.isActive() ? l.getOrderId() : null;
    }

    StatementLine toDomain() {
        return StatementLine.restore(id, brandId, statementId, orderId, orderNo, saleAmount, activeOrderId != null);
    }
}
