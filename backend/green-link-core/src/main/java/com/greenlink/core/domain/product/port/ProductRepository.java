package com.greenlink.core.domain.product.port;

import com.greenlink.core.domain.product.model.Product;
import com.greenlink.core.domain.product.model.ProductCategory;
import com.greenlink.core.domain.product.model.ProductCategoryFilter;
import com.greenlink.core.domain.product.model.ProductFilter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface ProductRepository {
    Product save(Product product);
    List<Product> saveAll(List<Product> products);
    Optional<Product> findByIdAndCompanyId(Long id, Long companyId);
    default Page<Product> search(Long companyId, String keyword, boolean enabledOnly, Pageable pageable) {
        return search(companyId, keyword, null, enabledOnly, pageable);
    }

    /** categoryFilter: null 이면 전체 */
    Page<Product> search(Long companyId, String keyword, ProductCategoryFilter categoryFilter, boolean enabledOnly,
                         Pageable pageable);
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
     * 수주사별 조건에 맞는 상품 수·최저가(상품 가격, 수수료 제외).
     * filter: 관엽 크기(기본상품 복사본은 기본상품 분류, 자체상품은 자기 분류) / 가격대·분재 상한(상품 가격 + 수주사 수수료 기준).
     */
    List<VendorMatch> findVendorMatches(ProductCategory category, ProductFilter filter, Long baseProductId,
                                        String keyword);

    record VendorMatch(Long companyId, long productCount, long minPrice) {}
}
