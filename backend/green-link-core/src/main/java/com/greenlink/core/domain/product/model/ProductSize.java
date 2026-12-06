package com.greenlink.core.domain.product.model;

/** 관엽 기본상품 크기 분류(관엽에만 쓴다). 규격은 화면 안내용. */
public enum ProductSize {
    TABLETOP("탁상용", "30~50cm"),
    SMALL("소형", "60~90cm"),
    MEDIUM("중형", "100~130cm"),
    LARGE("대형", "150~170cm"),
    XLARGE("특대형", "180cm 이상");

    private final String label;
    private final String spec;

    ProductSize(String label, String spec) {
        this.label = label;
        this.spec = spec;
    }

    /** 크기 분류를 쓰는 상품 종류인지(지금은 관엽만) */
    public static boolean appliesTo(ProductCategory category) {
        return category == ProductCategory.INDOOR;
    }

    public String getLabel() { return label; }
    public String getSpec() { return spec; }
}
