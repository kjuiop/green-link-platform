package com.greenlink.core.application.product.service;

import com.greenlink.core.application.common.dto.PageResult;
import com.greenlink.core.application.product.dto.ProductCommand;
import com.greenlink.core.application.product.dto.VendorProductResult;
import com.greenlink.core.application.product.usecase.ManageVendorProductsUseCase;
import com.greenlink.core.application.product.usecase.SearchAvailableProductsUseCase;
import com.greenlink.core.domain.admin.port.AdminRepository;
import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.company.port.CompanyRepository;
import com.greenlink.core.domain.product.model.BaseProduct;
import com.greenlink.core.domain.product.model.Product;
import com.greenlink.core.domain.product.model.ProductCategoryFilter;
import com.greenlink.core.domain.product.model.ProductClassification;
import com.greenlink.core.domain.product.model.ProductSize;
import com.greenlink.core.domain.product.port.BaseProductRepository;
import com.greenlink.core.domain.product.port.ProductRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.product.ProductErrorCode;
import com.greenlink.core.global.exception.vendor.VendorErrorCode;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class VendorProductService implements ManageVendorProductsUseCase, SearchAvailableProductsUseCase {

    private final ProductRepository productRepository;
    private final BaseProductRepository baseProductRepository;
    private final AdminRepository adminRepository;
    private final CompanyRepository companyRepository;

    public VendorProductService(ProductRepository productRepository,
                                BaseProductRepository baseProductRepository,
                                AdminRepository adminRepository,
                                CompanyRepository companyRepository) {
        this.productRepository = productRepository;
        this.baseProductRepository = baseProductRepository;
        this.adminRepository = adminRepository;
        this.companyRepository = companyRepository;
    }

    @Override
    public PageResult<VendorProductResult> getProducts(Long companyId, String keyword,
                                                       ProductCategoryFilter categoryFilter, Pageable pageable) {
        return toPage(productRepository.search(companyId, keyword, categoryFilter, false, pageable), vendorFee(companyId));
    }

    @Override
    public PageResult<VendorProductResult> searchAvailable(Long vendorAdminId, String keyword, Pageable pageable) {
        Long companyId = adminRepository.findById(vendorAdminId)
                .map(a -> a.getCompanyId())
                .filter(id -> id != null)
                .orElseThrow(() -> new BusinessException(VendorErrorCode.VENDOR_NOT_FOUND));
        long fee = vendorFee(companyId);
        PageResult<VendorProductResult> page = toPage(productRepository.search(companyId, keyword, true, pageable), fee);
        List<VendorProductResult> withFee = page.content().stream().map(r -> withPrice(r, r.price() + fee)).toList();
        return new PageResult<>(withFee, page.page(), page.size(), page.totalElements(), page.totalPages(), page.totalAmount());
    }

    private static VendorProductResult withPrice(VendorProductResult r, long price) {
        return new VendorProductResult(r.id(), r.name(), price, r.memo(), r.sortOrder(),
                r.enabled(), r.baseProductId(), r.basePrice(), r.createdAt(), r.category(), r.sizeClass(),
                r.priceBand(), r.priceCeiling());
    }

    @Override
    @Transactional
    public VendorProductResult createProduct(Long companyId, ProductCommand cmd) {
        Product saved = productRepository.save(
                Product.createOwn(companyId, cmd.name(), cmd.price(), cmd.memo(), cmd.sortOrder(), cmd.category(),
                        cmd.sizeClass()));
        return toResult(saved, null, vendorFee(companyId));
    }

    @Override
    @Transactional
    public VendorProductResult updateProduct(Long companyId, Long productId, ProductCommand cmd) {
        Product product = find(companyId, productId);
        product.update(cmd.name(), cmd.price(), cmd.memo(), cmd.sortOrder(), cmd.category(), cmd.sizeClass());
        return toResult(productRepository.save(product), null, vendorFee(companyId));
    }

    @Override
    @Transactional
    public void deleteProduct(Long companyId, Long productId) {
        Product product = find(companyId, productId);
        product.requireOwn();
        product.softDelete(LocalDateTime.now());
        productRepository.save(product);
    }

    @Override
    @Transactional
    public VendorProductResult changeSetting(Long companyId, Long productId, long price, boolean enabled) {
        Product product = find(companyId, productId);
        product.changeSetting(price, enabled);
        Product saved = productRepository.save(product);
        BaseProduct base = saved.isBaseCopy()
                ? baseProductRepository.findById(saved.getBaseProductId()).orElse(null)
                : null;
        return toResult(saved, base, vendorFee(companyId));
    }

    private Product find(Long companyId, Long productId) {
        return productRepository.findByIdAndCompanyId(productId, companyId)
                .orElseThrow(() -> new BusinessException(ProductErrorCode.PRODUCT_NOT_FOUND));
    }

    private long vendorFee(Long companyId) {
        return companyRepository.findById(companyId).map(Company::getVendorFee).orElse(0L);
    }

    private PageResult<VendorProductResult> toPage(Page<Product> page, long fee) {
        Set<Long> baseIds = page.getContent().stream()
                .map(Product::getBaseProductId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        Map<Long, BaseProduct> bases = baseIds.isEmpty() ? Map.of()
                : baseProductRepository.findAllByIdIn(baseIds).stream()
                        .collect(Collectors.toMap(BaseProduct::getId, Function.identity()));
        return PageResult.of(page.map(p -> toResult(p,
                p.getBaseProductId() == null ? null : bases.get(p.getBaseProductId()), fee)));
    }

    /**
     * base: 복사본이면 연결된 기본상품(기본가·크기 분류), fee: 이 수주사 수수료 — 가격대·상한은 발주 화면 가격(가격 + 수수료) 기준.
     */
    private VendorProductResult toResult(Product p, BaseProduct base, long fee) {
        ProductSize size = p.isBaseCopy() ? (base == null ? null : base.getSizeClass()) : p.getSizeClass();
        long orderPrice = p.getPrice() + fee;
        return new VendorProductResult(p.getId(), p.getName(), p.getPrice(), p.getMemo(), p.getSortOrder(),
                p.isEnabled(), p.getBaseProductId(), base == null ? null : base.getPrice(), p.getCreatedAt(),
                p.getCategory() != null ? p.getCategory().name() : null,
                size != null ? size.name() : null,
                ProductClassification.priceBand(p.getCategory(), orderPrice),
                ProductClassification.priceCeiling(p.getCategory(), orderPrice));
    }
}
