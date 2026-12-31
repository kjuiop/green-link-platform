package com.greenlink.shop.adapter.out.persistence.customer;

import com.greenlink.shopcore.domain.customer.model.CustomerExtras;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/** 고객별 보내는 분 목록(#1220, 예전 프로그램 보내는분1~10). sort_order 순서로 보여 준다 */
@Entity
@Table(name = "shop_customer_sender_names",
    indexes = @Index(name = "idx_shop_customer_sender_names_customer", columnList = "customer_id, sort_order"))
public class ShopCustomerSenderNameJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(nullable = false, length = CustomerExtras.SENDER_MAX)
    private String name;

    protected ShopCustomerSenderNameJpaEntity() {}

    static ShopCustomerSenderNameJpaEntity of(Long brandId, Long customerId, int sortOrder, String name) {
        ShopCustomerSenderNameJpaEntity e = new ShopCustomerSenderNameJpaEntity();
        e.brandId = brandId;
        e.customerId = customerId;
        e.sortOrder = sortOrder;
        e.name = name;
        return e;
    }

    Long getCustomerId() { return customerId; }
    int getSortOrder() { return sortOrder; }
    String getName() { return name; }
}
