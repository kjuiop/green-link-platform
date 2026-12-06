package com.greenlink.core.domain.product.port;

import com.greenlink.core.domain.product.model.Product;
import com.greenlink.core.domain.product.model.ProductCategory;
import com.greenlink.core.domain.product.model.ProductSizeFilter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface ProductRepository {
    Product save(Product product);
    List<Product> saveAll(List<Product> products);
    Optional<Product> findByIdAndCompanyId(Long id, Long companyId);
    Page<Product> search(Long companyId, String keyword, boolean enabledOnly, Pageable pageable);
    List<Product> findAllByBaseProductId(Long baseProductId);
    List<Product> findAllEnabledByCompanyId(Long companyId);
    List<Long> findBaseProductIdsByCompanyId(Long companyId);
    /** shop 동기화 전용. 삭제된 상품도 포함하므로 일반 조회에 쓰지 않는다. */
    List<Product> findAllOwnedIncludingDeletedAfterId(long afterId, int limit);
    List<Product> findDeletedBaseCopiesByCompanyId(Long companyId);
    default List<VendorMatch> findVendorMatches(ProductCategory category, Long baseProductId, String keyword) {
        return findVendorMatches(category, null, baseProductId, keyword);
    }

    /**
     * 수주사별 조건에 맞는 상품 수·최저가. sizeFilter(관엽 크기 분류)가 있으면 그 분류(또는 미분류) 기본상품의
     * 복사본만 — 수주사 자체 상품(기본상품 연결 없음)은 빠진다.
     */
    List<VendorMatch> findVendorMatches(ProductCategory category, ProductSizeFilter sizeFilter, Long baseProductId,
                                        String keyword);

    record VendorMatch(Long companyId, long productCount, long minPrice) {}
}
