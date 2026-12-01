package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.companyfeature.usecase.CheckCompanyFeatureUseCase;
import com.greenlink.core.domain.companyfeature.model.CompanyFeature;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.shopservice.ShopServiceErrorCode;
import org.springframework.stereotype.Component;

/** shop이 대리 발주할 수 있는 발주사. 회사별 SHOP_ORDER 기능이 켜진 회사만 허용한다. */
@Component
public class ShopOrderingCompanyAllowlist {

    private final CheckCompanyFeatureUseCase features;

    public ShopOrderingCompanyAllowlist(CheckCompanyFeatureUseCase features) {
        this.features = features;
    }

    public boolean contains(Long companyId) {
        return features.isEnabled(companyId, CompanyFeature.SHOP_ORDER);
    }

    public void require(Long companyId) {
        if (!contains(companyId)) {
            throw new BusinessException(ShopServiceErrorCode.ORDERING_COMPANY_NOT_ALLOWED);
        }
    }
}
