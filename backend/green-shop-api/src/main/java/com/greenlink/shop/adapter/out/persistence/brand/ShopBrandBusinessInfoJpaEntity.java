package com.greenlink.shop.adapter.out.persistence.brand;

import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/** 브랜드 사업체 정보(#1121), 브랜드당 1행 */
@Entity
@Table(name = "shop_brand_business_infos",
    uniqueConstraints = @UniqueConstraint(name = "uk_shop_brand_business_info_brand", columnNames = "brand_id"))
public class ShopBrandBusinessInfoJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "business_name", length = 50)
    private String businessName;

    @Column(name = "owner_name", length = 50)
    private String ownerName;

    @Column(name = "biz_no", length = 10)
    private String bizNo;

    @Column(length = 200)
    private String address;

    @Column(length = 11)
    private String phone;

    @Column(name = "bank_name", length = 30)
    private String bankName;

    @Column(name = "bank_account", length = 50)
    private String bankAccount;

    @Column(name = "account_holder", length = 50)
    private String accountHolder;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    protected ShopBrandBusinessInfoJpaEntity() {}

    static ShopBrandBusinessInfoJpaEntity of(Long brandId) {
        ShopBrandBusinessInfoJpaEntity e = new ShopBrandBusinessInfoJpaEntity();
        e.brandId = brandId;
        return e;
    }

    void apply(BrandBusinessInfo i) {
        businessName = i.businessName();
        ownerName = i.ownerName();
        bizNo = i.bizNo();
        address = i.address();
        phone = i.phone();
        bankName = i.bankName();
        bankAccount = i.bankAccount();
        accountHolder = i.accountHolder();
        updatedAt = i.updatedAt();
    }

    BrandBusinessInfo toDomain() {
        return new BrandBusinessInfo(brandId, businessName, ownerName, bizNo, address, phone, bankName, bankAccount,
            accountHolder, updatedAt);
    }
}
