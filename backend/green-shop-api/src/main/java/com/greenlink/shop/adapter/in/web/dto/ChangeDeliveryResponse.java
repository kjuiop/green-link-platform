package com.greenlink.shop.adapter.in.web.dto;

import java.util.List;

/** changes 가 비면 바꾼 것 없음. vendorAccepted 면 화면이 "꽃집에 전화로도 알려 주세요" 를 띄운다(#1196). */
public record ChangeDeliveryResponse(AdminOrderDetailResponse order, List<String> changes, boolean vendorAccepted) {}
