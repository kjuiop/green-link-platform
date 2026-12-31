package com.greenlink.shopcore.application.customer.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.customer.model.CustomerExtras;

/** 고객 추가 정보(#1220) 보기·수정. 권한은 고객 관리와 같다(브랜드 접근 규칙) */
public interface ShopCustomerExtrasUseCase {
    CustomerExtras get(ManagementActor actor, Long brandId, Long customerId);

    /** 통째로 바꾼다. 형식이 맞지 않으면 SHOP_CUSTOMER_009 */
    CustomerExtras update(ManagementActor actor, Long brandId, Long customerId, CustomerExtras extras);
}
