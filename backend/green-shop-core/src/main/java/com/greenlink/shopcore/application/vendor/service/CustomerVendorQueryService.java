package com.greenlink.shopcore.application.vendor.service;

import com.greenlink.shopcore.application.salesetting.usecase.BrandSaleSettingQueryUseCase;
import com.greenlink.shopcore.application.vendor.dto.CustomerVendor;
import com.greenlink.shopcore.application.vendor.dto.RegionGroup;
import com.greenlink.shopcore.application.vendor.usecase.CustomerVendorQueryUseCase;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.vendorregion.model.RegionNames;
import com.greenlink.shopcore.domain.vendorregion.model.VendorRegion;
import com.greenlink.shopcore.domain.vendorregion.port.VendorRegionRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class CustomerVendorQueryService implements CustomerVendorQueryUseCase {

    private static final int MAX_SIDO = 20;
    private static final int MAX_SIGUNGU = 30;

    private final BrandSaleSettingQueryUseCase productQuery;
    private final VendorRegionRepository regionRepository;

    public CustomerVendorQueryService(BrandSaleSettingQueryUseCase productQuery,
                                      VendorRegionRepository regionRepository) {
        this.productQuery = productQuery;
        this.regionRepository = regionRepository;
    }

    @Override
    public List<RegionGroup> regions(String slug) {
        Map<Long, List<BrandSaleSetting>> byVendor = exposedByVendor(slug);
        if (byVendor.isEmpty()) {
            return List.of();
        }
        Map<String, TreeSet<String>> sigungu = new TreeMap<>();
        Map<String, Boolean> whole = new TreeMap<>();
        for (VendorRegion r : regionRepository.findByVendorCompanyIdIn(byVendor.keySet())) {
            sigungu.computeIfAbsent(r.sido(), k -> new TreeSet<>());
            if (r.isWholeSido()) {
                whole.put(r.sido(), true);
            } else {
                sigungu.get(r.sido()).add(r.sigungu());
            }
        }
        return sigungu.entrySet().stream()
            .map(e -> new RegionGroup(e.getKey(), whole.getOrDefault(e.getKey(), false), List.copyOf(e.getValue())))
            .toList();
    }

    @Override
    public List<CustomerVendor> vendors(String slug, String sido, String sigungu) {
        String s = RegionNames.normalizeSido(sido);
        String g = RegionNames.normalizeSigungu(s, sigungu);
        if (s.isEmpty() || s.length() > MAX_SIDO || g.length() > MAX_SIGUNGU) {
            throw new ShopBusinessException(ShopErrorCode.VENDOR_REGION_INVALID);
        }
        Map<Long, List<BrandSaleSetting>> byVendor = exposedByVendor(slug);
        if (byVendor.isEmpty()) {
            return List.of();
        }
        Map<Long, List<VendorRegion>> regions = regionRepository.findByVendorCompanyIdIn(byVendor.keySet()).stream()
            .collect(Collectors.groupingBy(VendorRegion::vendorCompanyId));
        List<CustomerVendor> result = new ArrayList<>();
        byVendor.forEach((vendorId, products) -> {
            if (RegionNames.matches(regions.getOrDefault(vendorId, List.of()), s, g)) {
                long minPrice = products.stream().mapToLong(BrandSaleSetting::getSalePrice).min().orElse(0);
                result.add(new CustomerVendor(vendorId, products.getFirst().getVendorName(), minPrice, products));
            }
        });
        result.sort(Comparator.comparingLong(CustomerVendor::minPrice)
            .thenComparing(v -> v.name() == null ? "" : v.name())
            .thenComparing(CustomerVendor::companyId));
        return result;
    }

    /** 고객 노출 상품을 꽃집별로(상품 순서 유지). 브랜드가 없으면 BRAND_NOT_FOUND. */
    private Map<Long, List<BrandSaleSetting>> exposedByVendor(String slug) {
        Map<Long, List<BrandSaleSetting>> byVendor = new LinkedHashMap<>();
        for (BrandSaleSetting p : productQuery.listForCustomer(slug)) {
            if (p.getVendorCompanyId() != null) {
                byVendor.computeIfAbsent(p.getVendorCompanyId(), k -> new ArrayList<>()).add(p);
            }
        }
        return byVendor;
    }
}
