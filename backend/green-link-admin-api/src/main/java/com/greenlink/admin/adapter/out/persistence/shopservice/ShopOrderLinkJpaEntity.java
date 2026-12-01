package com.greenlink.admin.adapter.out.persistence.shopservice;

import com.greenlink.admin.adapter.out.persistence.BaseJpaEntity;
import com.greenlink.core.domain.shopservice.model.ShopOrderLink;
import jakarta.persistence.*;

@Entity
@Table(name = "shop_order_links",
        uniqueConstraints = @UniqueConstraint(name = "uk_shop_order_links_external_ref", columnNames = "external_ref"))
public class ShopOrderLinkJpaEntity extends BaseJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "external_ref", nullable = false, length = 100)
    private String externalRef;

    @Column(nullable = false)
    private Long orderId;

    @Column(nullable = false)
    private Long orderingCompanyId;

    protected ShopOrderLinkJpaEntity() {}

    static ShopOrderLinkJpaEntity from(ShopOrderLink l) {
        ShopOrderLinkJpaEntity e = new ShopOrderLinkJpaEntity();
        e.externalRef = l.getExternalRef();
        e.orderId = l.getOrderId();
        e.orderingCompanyId = l.getOrderingCompanyId();
        return e;
    }

    ShopOrderLink toDomain() {
        return ShopOrderLink.of(id, externalRef, orderId, orderingCompanyId);
    }
}
