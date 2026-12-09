package com.greenlink.shopcore.application.order.dto;

/** 신규 주문 팝업 판매 상품 검색 결과(#1081). onurimPrice 는 참고 발주가 — shop 관리자에게만 */
public record IntakeProductOption(Long saleSettingId, String name, String category, String vendorName,
                                  Long salePrice, long onurimPrice, boolean displayed) {}
