package com.greenlink.shop.adapter.out.persistence.point;

import com.greenlink.shopcore.domain.point.model.OrderPointPlan;
import com.greenlink.shopcore.domain.point.model.PointRateSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/** 주문 줄별 적용률·대상 금액·예상 포인트 스냅샷(#1207) */
@Entity
@Table(name = "shop_order_point_lines",
    indexes = @Index(name = "idx_shop_order_point_lines_order", columnList = "order_id, line_no"))
public class ShopOrderPointLineJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "line_no", nullable = false)
    private int lineNo;

    @Column(name = "line_key", nullable = false, length = 330)
    private String key;

    @Column(length = 200)
    private String name;

    @Column(name = "line_amount", nullable = false)
    private long lineAmount;

    @Column(name = "base_amount", nullable = false)
    private long baseAmount;

    @Column(name = "rate_bp", nullable = false)
    private int rateBp;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PointRateSource source;

    @Column(nullable = false)
    private long points;

    protected ShopOrderPointLineJpaEntity() {}

    static ShopOrderPointLineJpaEntity of(Long orderId, int lineNo, OrderPointPlan.Line l) {
        ShopOrderPointLineJpaEntity e = new ShopOrderPointLineJpaEntity();
        e.orderId = orderId;
        e.lineNo = lineNo;
        e.key = l.key().length() > 330 ? l.key().substring(0, 330) : l.key();
        e.name = l.name();
        e.lineAmount = l.lineAmount();
        e.baseAmount = l.baseAmount();
        e.rateBp = l.rateBp();
        e.source = l.source();
        e.points = l.points();
        return e;
    }

    OrderPointPlan.Line toDomain() {
        return new OrderPointPlan.Line(key, name, lineAmount, baseAmount, rateBp, source, points);
    }
}
