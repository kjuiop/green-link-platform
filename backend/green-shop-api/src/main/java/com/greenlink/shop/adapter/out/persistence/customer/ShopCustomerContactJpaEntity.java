package com.greenlink.shop.adapter.out.persistence.customer;

import com.greenlink.shopcore.domain.customer.model.CustomerContact;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** 고객 연락처(#1142). 같은 번호가 여러 고객에 있어도 되므로 번호 유니크 제약은 두지 않는다 */
@Entity
@Table(name = "shop_customer_contacts",
    indexes = @Index(name = "idx_shop_customer_contacts_customer", columnList = "brand_id, customer_id"))
public class ShopCustomerContactJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(nullable = false, length = CustomerContact.NAME_MAX)
    private String name;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(length = CustomerContact.MEMO_MAX)
    private String memo;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected ShopCustomerContactJpaEntity() {}

    static ShopCustomerContactJpaEntity from(CustomerContact c) {
        ShopCustomerContactJpaEntity e = new ShopCustomerContactJpaEntity();
        e.id = c.getId();
        e.brandId = c.getBrandId();
        e.customerId = c.getCustomerId();
        e.createdAt = c.getCreatedAt();
        e.apply(c);
        return e;
    }

    void apply(CustomerContact c) {
        this.name = c.getName();
        this.phone = c.getPhone();
        this.memo = c.getMemo();
        this.updatedAt = c.getUpdatedAt();
    }

    CustomerContact toDomain() {
        return CustomerContact.restore(id, brandId, customerId, name, phone, memo, createdAt, updatedAt);
    }
}
