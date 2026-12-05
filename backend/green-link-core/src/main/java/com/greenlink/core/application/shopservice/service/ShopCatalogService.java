package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.shopservice.dto.ShopProductResult;
import com.greenlink.core.application.shopservice.dto.ShopVendorResult;
import com.greenlink.core.application.shopservice.usecase.GetShopCatalogUseCase;
import com.greenlink.core.domain.product.port.ProductRepository;
import com.greenlink.core.domain.product.port.ProductRepository.VendorMatch;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.shopservice.ShopServiceErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ShopCatalogService implements GetShopCatalogUseCase {

    private final ProductRepository productRepository;
    private final ShopVendorResolver vendorResolver;

    public ShopCatalogService(ProductRepository productRepository, ShopVendorResolver vendorResolver) {
        this.productRepository = productRepository;
        this.vendorResolver = vendorResolver;
    }

    @Override
    public List<ShopVendorResult> getVendors(String sido, String sigungu) {
        List<VendorMatch> matches = productRepository.findVendorMatches(null, null, null);
        if (matches.isEmpty()) return List.of();

        Map<Long, VendorMatch> matchByCompany = matches.stream()
                .collect(Collectors.toMap(VendorMatch::companyId, Function.identity()));

        return vendorResolver.findAvailable(matchByCompany.keySet()).stream()
                .filter(v -> ShopVendorResolver.matchesRegion(v.regions(), sido, sigungu))
                .map(v -> {
                    VendorMatch m = matchByCompany.get(v.company().getId());
                    return new ShopVendorResult(
                            v.company().getId(),
                            v.company().getCompanyName(),
                            v.regions().stream().map(r -> new ShopVendorResult.Region(r.sido(), r.sigungu())).toList(),
                            m.productCount(),
                            m.minPrice() + v.company().getVendorFee());
                })
                .sorted(Comparator.comparingLong(ShopVendorResult::minPrice)
                        .thenComparing(ShopVendorResult::companyName))
                .toList();
    }

    @Override
    public List<ShopProductResult> getProducts(Long vendorCompanyId) {
        ShopVendorResolver.Vendor vendor = vendorResolver.findAvailable(List.of(vendorCompanyId)).stream()
                .findFirst()
                .orElseThrow(() -> new BusinessException(ShopServiceErrorCode.VENDOR_NOT_AVAILABLE));
        long fee = vendor.company().getVendorFee();

        return productRepository.findAllEnabledByCompanyId(vendorCompanyId).stream()
                .map(p -> new ShopProductResult(
                        p.getId(),
                        p.getName(),
                        p.getPrice() + fee,
                        p.getCategory() != null ? p.getCategory().name() : null,
                        p.getSortOrder(),
                        p.getMemo()))
                .toList();
    }
}
