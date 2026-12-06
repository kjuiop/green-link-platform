package com.greenlink.admin.adapter.out.persistence.company;

import com.greenlink.core.domain.company.model.CompanyCapability;
import jakarta.persistence.*;

@Entity
@Table(name = "company_capabilities")
public class CompanyCapabilityJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long companyId;

    // VARCHAR: MySQL ENUM 이면 새 값(분재 등)을 ddl-auto 가 추가하지 못한다
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, columnDefinition = "VARCHAR(30) NOT NULL")
    private CompanyCapability category;

    protected CompanyCapabilityJpaEntity() {}

    public static CompanyCapabilityJpaEntity from(Long companyId, CompanyCapability category) {
        CompanyCapabilityJpaEntity e = new CompanyCapabilityJpaEntity();
        e.companyId = companyId;
        e.category = category;
        return e;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public CompanyCapability toDomain() {
        return category;
    }
}
