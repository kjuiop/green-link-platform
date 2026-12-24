package com.greenlink.shopcore.application.customer.dto;

import com.greenlink.shopcore.domain.customer.model.ShopCustomer;

import java.util.List;

/** 등록 전 중복 찾기(#1095): 같은 전화번호 고객(있으면 등록 불가)·같은 사업자번호 고객(경고만) */
public record CustomerDuplicates(ShopCustomer samePhone, List<ShopCustomer> sameBizNo) {}
