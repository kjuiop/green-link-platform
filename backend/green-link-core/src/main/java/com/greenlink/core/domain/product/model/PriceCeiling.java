package com.greenlink.core.domain.product.model;

import java.util.List;

/** 분재 가격 상한(검색용). 누적 조회: "20만원 이하"는 10만원 이하 상품도 포함. 발주 화면 가격 기준. */
public final class PriceCeiling {

    public static final List<Long> VALUES = List.of(100_000L, 200_000L, 300_000L);

    private PriceCeiling() {}

    public static boolean appliesTo(ProductCategory category) {
        return category == ProductCategory.BONSAI;
    }

    /** 허용된 상한인지. 아니면 IllegalArgumentException(요청 400) */
    public static long require(long ceiling) {
        if (!VALUES.contains(ceiling)) {
            throw new IllegalArgumentException("가격 상한은 " + VALUES + " 중 하나여야 합니다.");
        }
        return ceiling;
    }

    /** 가격이 들어가는 가장 낮은 상한(표시용), 어느 상한보다 비싸면 null */
    public static Long lowestFor(long price) {
        return VALUES.stream().filter(v -> price <= v).findFirst().orElse(null);
    }
}
