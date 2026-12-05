package com.greenlink.shopcore.application.customer.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.customer.dto.CustomerDetailView;
import com.greenlink.shopcore.application.customer.dto.CustomerListView;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerType;

/** shop-admin 고객 관리. 슈퍼·파트너·브랜드 관리자 공용 — 브랜드 접근 규칙은 주문 관리와 같다. */
public interface ShopCustomerManagementUseCase {
    CustomerListView list(ManagementActor actor, Long brandId, String keyword, ShopCustomerType type, int page, int size);
    CustomerDetailView get(ManagementActor actor, Long brandId, Long customerId);
    CustomerDetailView updateMemo(ManagementActor actor, Long brandId, Long customerId, String memo);
}
