package com.greenlink.shopcore.domain.ownproduct.model;

/** 자체 상품 카테고리(#1099, 명세 4.3) */
public enum OwnProductCategory {
    FUNERAL_WREATH("근조화환"),
    CELEBRATION_WREATH("축하화환"),
    RICE_WREATH("쌀화환"),
    ORIENTAL_ORCHID("동양란"),
    WESTERN_ORCHID("서양란"),
    BASKET_BOUQUET("꽃바구니/꽃다발"),
    FOLIAGE("관엽식물"),
    OTHER("기타");

    private final String label;

    OwnProductCategory(String label) { this.label = label; }

    public String label() { return label; }
}
