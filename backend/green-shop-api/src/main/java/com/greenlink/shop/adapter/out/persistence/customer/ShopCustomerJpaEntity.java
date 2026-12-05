package com.greenlink.shop.adapter.out.persistence.customer;

import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

@Entity
@Table(name = "shop_customers",
    uniqueConstraints = @UniqueConstraint(name = "uk_shop_customers_brand_phone", columnNames = {"brand_id", "phone"}),
    indexes = @Index(name = "idx_shop_customers_brand_last_order", columnList = "brand_id, last_order_at"))
public class ShopCustomerJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    /** 숫자만 */
    @Column(nullable = false, length = 20)
    private String phone;

    @Column(nullable = false, length = 50)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "VARCHAR(20) NOT NULL")
    private ShopCustomerType type;

    @Column(length = ShopCustomer.MEMO_MAX)
    private String memo;

    @Column(name = "memo_updated_by")
    private Long memoUpdatedBy;

    @Column(name = "memo_updated_by_name", length = 50)
    private String memoUpdatedByName;

    @Column(name = "memo_updated_at")
    private LocalDateTime memoUpdatedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "last_order_at")
    private LocalDateTime lastOrderAt;

    protected ShopCustomerJpaEntity() {}

    static ShopCustomerJpaEntity from(ShopCustomer c) {
        ShopCustomerJpaEntity e = new ShopCustomerJpaEntity();
        e.brandId = c.getBrandId();
        e.companyId = c.getCompanyId();
        e.phone = c.getPhone();
        e.createdAt = c.getCreatedAt();
        e.applyOrder(c);
        e.applyMemo(c);
        return e;
    }

    /** 주문 정보(이름·유형·최근 주문)만 반영 */
    void applyOrder(ShopCustomer c) {
        this.name = c.getName();
        this.type = c.getType();
        this.lastOrderAt = c.getLastOrderAt();
    }

    void applyMemo(ShopCustomer c) {
        this.memo = c.getMemo();
        this.memoUpdatedBy = c.getMemoUpdatedBy();
        this.memoUpdatedByName = c.getMemoUpdatedByName();
        this.memoUpdatedAt = c.getMemoUpdatedAt();
    }

    ShopCustomer toDomain() {
        return ShopCustomer.restore(id, brandId, companyId, phone, name, type, memo, memoUpdatedBy, memoUpdatedByName,
            memoUpdatedAt, createdAt, lastOrderAt);
    }
}
