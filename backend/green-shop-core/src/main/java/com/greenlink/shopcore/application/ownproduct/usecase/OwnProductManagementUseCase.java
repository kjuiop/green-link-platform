package com.greenlink.shopcore.application.ownproduct.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProduct;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductFilter;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductPage;

/** shop-admin 자체 상품 관리(#1099). 슈퍼·파트너·브랜드 관리자 공용 — 브랜드 접근 규칙은 주문 관리와 같다. */
public interface OwnProductManagementUseCase {
    OwnProductPage list(ManagementActor actor, Long brandId, OwnProductFilter filter, int page, int size);
    /** 같은 브랜드에 같은 상품코드가 있으면 SHOP_PRODUCT_003 */
    OwnProduct create(ManagementActor actor, Long brandId, OwnProduct.Fields fields);
    /** 바꿔도 지난 주문은 그대로(주문에는 스냅샷) */
    OwnProduct update(ManagementActor actor, Long brandId, Long productId, OwnProduct.Fields fields);
    /** 사용 중지·다시 사용. 중지하면 주문 팝업에 나오지 않는다 */
    OwnProduct setActive(ManagementActor actor, Long brandId, Long productId, boolean active);
}
