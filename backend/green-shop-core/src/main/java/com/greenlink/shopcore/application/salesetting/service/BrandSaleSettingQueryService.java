package com.greenlink.shopcore.application.salesetting.service;

import com.greenlink.shopcore.application.salesetting.usecase.BrandSaleSettingQueryUseCase;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class BrandSaleSettingQueryService implements BrandSaleSettingQueryUseCase {

    private static final Comparator<BrandSaleSetting> ORDER = Comparator
        .comparing((BrandSaleSetting s) -> s.getCategory() == null ? 1 : 0)
        .thenComparing(s -> s.getCategory() == null ? "" : s.getCategory())
        .thenComparingInt(BrandSaleSetting::getSortOrder)
        .thenComparing(BrandSaleSetting::getId);

    private final ShopBrandRepository brandRepository;
    private final BrandSaleSettingRepository repository;

    public BrandSaleSettingQueryService(ShopBrandRepository brandRepository, BrandSaleSettingRepository repository) {
        this.brandRepository = brandRepository;
        this.repository = repository;
    }

    @Override
    public List<BrandSaleSetting> listForCustomer(String slug) {
        String normalized = slug == null ? "" : slug.trim().toLowerCase(java.util.Locale.ROOT);
        ShopBrand brand = brandRepository.findBySlug(normalized)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));
        return repository.findExposedByBrandId(brand.getId()).stream()
            .filter(BrandSaleSetting::isExposedToCustomer)
            .sorted(ORDER)
            .toList();
    }
}
