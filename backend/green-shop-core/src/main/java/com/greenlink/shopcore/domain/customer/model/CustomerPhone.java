package com.greenlink.shopcore.domain.customer.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.util.regex.Pattern;

/** 직원이 등록하는 고객 전화번호(#1095): 숫자만, 0으로 시작하는 9~11자리 — 휴대폰·유선 모두 */
public final class CustomerPhone {

    private static final Pattern VALID = Pattern.compile("^0\\d{8,10}$");

    private CustomerPhone() {}

    public static String normalize(String raw) {
        String digits = raw == null ? "" : raw.replaceAll("\\D", "");
        if (!VALID.matcher(digits).matches()) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_PHONE_FIELD_INVALID);
        }
        return digits;
    }
}
