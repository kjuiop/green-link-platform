package com.greenlink.core.domain.product.port;

import com.greenlink.core.domain.product.model.Product;
import com.greenlink.core.domain.product.model.ProductCategory;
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
    List<VendorMatch> findVendorMatches(ProductCategory category, Long baseProductId, String keyword);

    record VendorMatch(Long companyId, long productCount, long minPrice) {}
}
