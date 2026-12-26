package com.greenlink.shopcore.domain.point.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 적립률(#1207) — 0~100%, 소수 둘째 자리까지. 저장은 만분율 정수(2.5% = 250)로 해 계산에 소수 오차가 없게 한다.
 * 포인트 = 대상 금액 × 만분율 / 10000, 소수점 버림.
 */
public final class PointRate {

    public static final int MAX_BP = 10_000;

    private PointRate() {}

    /** 화면 % 값 → 만분율. null 은 미설정 그대로 */
    public static Integer fromPercent(BigDecimal percent) {
        if (percent == null) {
            return null;
        }
        if (percent.signum() < 0 || percent.compareTo(BigDecimal.valueOf(100)) > 0
            || percent.stripTrailingZeros().scale() > 2) {
            throw new ShopBusinessException(ShopErrorCode.POINT_RATE_INVALID);
        }
        return percent.movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).intValueExact();
    }

    public static BigDecimal toPercent(Integer bp) {
        if (bp == null) {
            return null;
        }
        BigDecimal v = BigDecimal.valueOf(bp, 2).stripTrailingZeros();
        return v.scale() < 0 ? v.setScale(0) : v; // 10.00 → 1E+1 이 아니라 10
    }

    public static void requireValid(Integer bp) {
        if (bp != null && (bp < 0 || bp > MAX_BP)) {
            throw new ShopBusinessException(ShopErrorCode.POINT_RATE_INVALID);
        }
    }

    public static long points(long base, int bp) {
        if (base <= 0 || bp <= 0) {
            return 0;
        }
        return Math.floorDiv(base * bp, MAX_BP);
    }
}
