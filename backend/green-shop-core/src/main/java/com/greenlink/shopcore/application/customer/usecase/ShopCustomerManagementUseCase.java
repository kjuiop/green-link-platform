package com.greenlink.shopcore.application.customer.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.customer.dto.CustomerDetailView;
import com.greenlink.shopcore.application.customer.dto.CustomerDuplicates;
import com.greenlink.shopcore.application.customer.dto.CustomerProfileCommand;
import com.greenlink.shopcore.application.customer.dto.CustomerListView;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerType;

/** shop-admin 고객 관리. 슈퍼·파트너·브랜드 관리자 공용 — 브랜드 접근 규칙은 주문 관리와 같다. */
public interface ShopCustomerManagementUseCase {
    CustomerListView list(ManagementActor actor, Long brandId, String keyword, ShopCustomerType type,
                          ShopCustomerSegment segment, int page, int size);
    CustomerDetailView get(ManagementActor actor, Long brandId, Long customerId);
    CustomerDetailView updateMemo(ManagementActor actor, Long brandId, Long customerId, String memo);
    /** 직원 등록(#1095). 같은 전화번호가 있으면 SHOP_CUSTOMER_004 */
    CustomerDetailView register(ManagementActor actor, Long brandId, CustomerProfileCommand command);
    /** 이름(비회원만)·거래처 정보 수정(#1095). 전화번호는 바꾸지 않는다 */
    CustomerDetailView updateProfile(ManagementActor actor, Long brandId, Long customerId, CustomerProfileCommand command);
    /** 등록 전 중복 찾기(#1095). phone·bizNo 는 비어 있거나 형식이 틀리면 그 항목은 찾지 않는다 */
    CustomerDuplicates duplicates(ManagementActor actor, Long brandId, String phone, String bizNo);
}
