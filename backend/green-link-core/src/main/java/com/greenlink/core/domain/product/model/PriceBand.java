package com.greenlink.core.domain.product.model;

/**
 * 가격대(검색용, 저장하지 않고 가격에서 계산). 3~9만원대는 만원 단위, 10·20·30만원대는 10만원 단위,
 * 40만원대는 40만원 이상, 3만원 미만은 따로. 발주 화면 검색은 발주 화면 가격(상품 가격 + 수주사 수수료) 기준.
 */
public enum PriceBand {
    UNDER_3("3만원 미만", 0, 30_000L),
    W3("3만원대", 30_000, 40_000L),
    W4("4만원대", 40_000, 50_000L),
    W5("5만원대", 50_000, 60_000L),
    W6("6만원대", 60_000, 70_000L),
    W7("7만원대", 70_000, 80_000L),
    W8("8만원대", 80_000, 90_000L),
    W9("9만원대", 90_000, 100_000L),
    W10("10만원대", 100_000, 200_000L),
    W20("20만원대", 200_000, 300_000L),
    W30("30만원대", 300_000, 400_000L),
    W40("40만원대", 400_000, null);

    private final String label;
    private final long min;
    private final Long maxExclusive;

    PriceBand(String label, long min, Long maxExclusive) {
        this.label = label;
        this.min = min;
        this.maxExclusive = maxExclusive;
    }

    public static PriceBand of(long price) {
        for (PriceBand b : values()) {
            if (price >= b.min && (b.maxExclusive == null || price < b.maxExclusive)) {
                return b;
            }
        }
        return UNDER_3; // 음수 가격은 없지만 방어
    }

    /** 가격대를 쓰는 상품 종류인지(관엽=크기, 분재=가격 상한은 제외) */
    public static boolean appliesTo(ProductCategory category) {
        return category != null && !ProductSize.appliesTo(category) && !PriceCeiling.appliesTo(category);
    }

    public String getLabel() { return label; }
    public long getMin() { return min; }
    /** 상한(미포함), 40만원대는 null */
    public Long getMaxExclusive() { return maxExclusive; }
}
