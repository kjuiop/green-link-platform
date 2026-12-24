package com.greenlink.admin.adapter.out.persistence.order;

import com.greenlink.admin.adapter.out.persistence.BaseJpaEntity;
import com.greenlink.core.domain.order.model.OrderRequestKey;
import jakarta.persistence.*;

@Entity
@Table(name = "order_request_keys",
        uniqueConstraints = @UniqueConstraint(name = "uk_order_request_keys_request_key", columnNames = "request_key"))
public class OrderRequestKeyJpaEntity extends BaseJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_key", nullable = false, length = 100)
    private String requestKey;

    @Column(nullable = false)
    private Long orderId;

    private Long orderingCompanyId;

    protected OrderRequestKeyJpaEntity() {}

    static OrderRequestKeyJpaEntity from(OrderRequestKey k) {
        OrderRequestKeyJpaEntity e = new OrderRequestKeyJpaEntity();
        e.requestKey = k.getRequestKey();
        e.orderId = k.getOrderId();
        e.orderingCompanyId = k.getOrderingCompanyId();
        return e;
    }

    OrderRequestKey toDomain() {
        return OrderRequestKey.of(id, requestKey, orderId, orderingCompanyId);
    }
}
