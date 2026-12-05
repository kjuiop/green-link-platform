package com.greenlink.shopcore.application.salesetting.usecase;

import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;

import java.util.List;

public interface BrandSaleSettingQueryUseCase {
    /** 고객에게 노출 가능한 설정만 반환한다. slug에 해당하는 브랜드가 없으면 BRAND_NOT_FOUND. */
    List<BrandSaleSetting> listForCustomer(String slug);
}
