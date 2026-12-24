package com.greenlink.shopcore.application.customer.dto;

import com.greenlink.shopcore.domain.customer.model.CustomerProfile;

/**
 * 직원의 고객 등록·거래처 정보 수정(#1095). phone 은 등록 때만 쓴다(수정은 번호를 바꾸지 않는다).
 * 값 검증은 도메인(CustomerPhone·CustomerProfile·ShopCustomer)이 한다.
 */
public record CustomerProfileCommand(String phone, String name, CustomerProfile profile) {}
