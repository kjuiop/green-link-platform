package com.greenlink.shop.adapter.out.persistence.customer;

import com.greenlink.shopcore.domain.customer.model.CustomerExtras;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.List;

/** 고객 추가 정보(#1220). 고객당 한 행(customer_id 가 키). 보내는 분은 shop_customer_sender_names */
@Entity
@Table(name = "shop_customer_extras")
public class ShopCustomerExtrasJpaEntity {

    @Id
    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "legacy_no", length = CustomerExtras.LEGACY_NO_MAX)
    private String legacyNo;

    @Column(name = "group_code", length = CustomerExtras.CODE_MAX)
    private String groupCode;

    @Column(name = "ceo_name", length = CustomerExtras.NAME_MAX)
    private String ceoName;

    @Column(length = CustomerExtras.NAME_MAX)
    private String department;

    @Column(name = "job_title", length = CustomerExtras.NAME_MAX)
    private String jobTitle;

    @Column(length = CustomerExtras.TEL_MAX)
    private String tel;

    @Column(name = "work_postal_code", length = 5)
    private String workPostalCode;

    @Column(name = "work_address", length = CustomerExtras.ADDRESS_MAX)
    private String workAddress;

    @Column(name = "home_postal_code", length = 5)
    private String homePostalCode;

    @Column(name = "home_address", length = CustomerExtras.ADDRESS_MAX)
    private String homeAddress;

    @Column(length = CustomerExtras.NAME_MAX)
    private String orderer;

    @Column(name = "birth_date")
    private LocalDate birthDate;

    private LocalDate anniversary;

    @Column(name = "biz_name", length = CustomerExtras.BIZ_NAME_MAX)
    private String bizName;

    @Column(name = "legacy_registered_on")
    private LocalDate legacyRegisteredOn;

    @Column(name = "legacy_order_count")
    private Integer legacyOrderCount;

    protected ShopCustomerExtrasJpaEntity() {}

    static ShopCustomerExtrasJpaEntity of(Long brandId, Long customerId) {
        ShopCustomerExtrasJpaEntity e = new ShopCustomerExtrasJpaEntity();
        e.brandId = brandId;
        e.customerId = customerId;
        return e;
    }

    void apply(CustomerExtras x) {
        legacyNo = x.legacyNo();
        groupCode = x.groupCode();
        ceoName = x.ceoName();
        department = x.department();
        jobTitle = x.jobTitle();
        tel = x.tel();
        workPostalCode = x.workPostalCode();
        workAddress = x.workAddress();
        homePostalCode = x.homePostalCode();
        homeAddress = x.homeAddress();
        orderer = x.orderer();
        birthDate = x.birthDate();
        anniversary = x.anniversary();
        bizName = x.bizName();
        legacyRegisteredOn = x.legacyRegisteredOn();
        legacyOrderCount = x.legacyOrderCount();
    }

    CustomerExtras toDomain(List<String> senderNames) {
        return new CustomerExtras(legacyNo, groupCode, ceoName, department, jobTitle, tel, workPostalCode, workAddress,
            homePostalCode, homeAddress, orderer, birthDate, anniversary, bizName, legacyRegisteredOn, legacyOrderCount,
            senderNames);
    }

    Long getCustomerId() { return customerId; }
}
