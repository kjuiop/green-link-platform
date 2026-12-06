package com.greenlink.core.application.product.usecase;

import com.greenlink.core.application.product.dto.VendorSearchResult;
import com.greenlink.core.domain.product.model.ProductCategory;
import com.greenlink.core.domain.product.model.ProductFilter;

import java.util.List;

public interface SearchVendorsByProductUseCase {
    default List<VendorSearchResult> search(ProductCategory category, Long baseProductId, String keyword,
                                            String sido, String sigungu) {
        return search(category, null, baseProductId, keyword, sido, sigungu);
    }

    /** filter: 크기·가격대·분재 상한 중 하나(없으면 null) */
    List<VendorSearchResult> search(ProductCategory category, ProductFilter filter, Long baseProductId,
                                    String keyword, String sido, String sigungu);
}
