package com.greenlink.core.domain.companyfeature.model;

import com.greenlink.core.domain.company.model.CompanyType;

import java.util.Set;

public enum CompanyFeature {

    SHOP_ORDER("shop 대리 발주", Set.of(CompanyType.ORDERING, CompanyType.BOTH));

    private final String label;
    private final Set<CompanyType> allowedTypes;

    CompanyFeature(String label, Set<CompanyType> allowedTypes) {
        this.label = label;
        this.allowedTypes = allowedTypes;
    }

    public boolean isAllowedFor(CompanyType type) {
        return type != null && allowedTypes.contains(type);
    }

    public String getLabel() {
        return label;
    }
}
