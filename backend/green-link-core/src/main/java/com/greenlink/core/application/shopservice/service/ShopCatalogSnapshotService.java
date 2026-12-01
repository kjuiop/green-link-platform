package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.shopservice.dto.ShopCatalogProductPage;
import com.greenlink.core.application.shopservice.dto.ShopCatalogVendorResult;
import com.greenlink.core.application.shopservice.usecase.GetShopCatalogSnapshotUseCase;
import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.company.model.CompanyRegion;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.company.port.CompanyRepository;
import com.greenlink.core.domain.product.model.Product;
import com.greenlink.core.domain.product.port.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** shop 동기화용 전체 스냅샷. 숨김·삭제 상품과 영업 불가 수주사도 상태값과 함께 내려준다. */
@Service
@Transactional(readOnly = true)
public class ShopCatalogSnapshotService implements GetShopCatalogSnapshotUseCase {

    static final int DEFAULT_MAX_SIZE = 500;

    private final ProductRepository productRepository;
    private final CompanyRepository companyRepository;
    private final ShopVendorResolver vendorResolver;

    public ShopCatalogSnapshotService(ProductRepository productRepository,
                                      CompanyRepository companyRepository,
                                      ShopVendorResolver vendorResolver) {
        this.productRepository = productRepository;
        this.companyRepository = companyRepository;
        this.vendorResolver = vendorResolver;
    }

    @Override
    public List<ShopCatalogVendorResult> getVendors() {
        List<Company> vendors = companyRepository.findAllByTypeIn(List.of(CompanyType.VENDOR, CompanyType.BOTH));
        if (vendors.isEmpty()) return List.of();
        List<Long> ids = vendors.stream().map(Company::getId).toList();
        Set<Long> available = availableIds(ids);
        Map<Long, List<CompanyRegion>> regions = companyRepository.findRegionsByCompanyIdIn(ids);

        return vendors.stream()
                .map(c -> new ShopCatalogVendorResult(
                        c.getId(),
                        c.getCompanyName(),
                        available.contains(c.getId()),
                        regions.getOrDefault(c.getId(), List.of()).stream()
                                .map(r -> new ShopCatalogVendorResult.Region(r.sido(), r.sigungu()))
                                .toList()))
                .toList();
    }

    @Override
    public ShopCatalogProductPage getProducts(long afterId, int size) {
        int limit = Math.min(Math.max(size, 1), DEFAULT_MAX_SIZE);
        List<Product> products = productRepository.findAllOwnedIncludingDeletedAfterId(Math.max(afterId, 0), limit);
        if (products.isEmpty()) return new ShopCatalogProductPage(List.of(), null);

        List<Long> companyIds = products.stream().map(Product::getCompanyId).distinct().toList();
        Map<Long, Company> companies = companyRepository.findAllByIdIn(companyIds).stream()
                .collect(Collectors.toMap(Company::getId, Function.identity()));
        Set<Long> available = availableIds(companyIds);

        List<ShopCatalogProductPage.Item> items = products.stream()
                .map(p -> {
                    Company c = companies.get(p.getCompanyId());
                    long fee = c != null ? c.getVendorFee() : 0L;
                    return new ShopCatalogProductPage.Item(
                            p.getId(), p.getCompanyId(), p.getName(), p.getPrice() + fee,
                            p.isEnabled(), p.isDeleted(), available.contains(p.getCompanyId()),
                            p.getCategory() != null ? p.getCategory().name() : null,
                            p.getSortOrder(), p.getMemo());
                })
                .toList();
        Long next = products.size() == limit ? products.get(products.size() - 1).getId() : null;
        return new ShopCatalogProductPage(items, next);
    }

    private Set<Long> availableIds(List<Long> companyIds) {
        return vendorResolver.findAvailable(companyIds).stream()
                .map(v -> v.company().getId())
                .collect(Collectors.toSet());
    }
}
