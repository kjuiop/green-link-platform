package com.greenlink.shopcore.application.order.dto;

/** 신규 주문 팝업 자체 상품 검색 결과(#1099). 사용 중인 상품만. photoUrl 은 대표 사진(#1103), 없으면 null */
public record IntakeOwnProductOption(Long ownProductId, String code, String name, String category, String spec,
                                     long salePrice, String photoUrl) {}
