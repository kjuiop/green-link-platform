package com.greenlink.shopcore.application.vendor.dto;

import java.util.List;

/** 주문 가능한 지역. whole 이면 시도 어디든 배송하는 꽃집이 있다(시군구 목록과 별개로). */
public record RegionGroup(String sido, boolean whole, List<String> sigunguList) {}
