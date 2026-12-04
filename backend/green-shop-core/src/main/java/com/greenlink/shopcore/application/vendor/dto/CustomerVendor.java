package com.greenlink.shopcore.application.vendor.dto;

import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;

import java.util.List;

/** 고객에게 보여 줄 꽃집과 노출 상품(고객 순서로 정렬됨). */
public record CustomerVendor(Long companyId, String name, long minPrice, List<BrandSaleSetting> products) {}
