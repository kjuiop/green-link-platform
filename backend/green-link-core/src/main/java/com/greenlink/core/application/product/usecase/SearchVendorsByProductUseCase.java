package com.greenlink.core.application.product.usecase;

import com.greenlink.core.application.product.dto.VendorSearchResult;
import com.greenlink.core.domain.product.model.ProductCategory;
import com.greenlink.core.domain.product.model.ProductSizeFilter;

import java.util.List;

public interface SearchVendorsByProductUseCase {
    default List<VendorSearchResult> search(ProductCategory category, Long baseProductId, String keyword,
                                            String sido, String sigungu) {
        return search(category, null, baseProductId, keyword, sido, sigungu);
    }

    /** sizeFilter: 관엽 크기 분류 조건(없으면 null) */
    List<VendorSearchResult> search(ProductCategory category, ProductSizeFilter sizeFilter, Long baseProductId,
                                    String keyword, String sido, String sigungu);
}
