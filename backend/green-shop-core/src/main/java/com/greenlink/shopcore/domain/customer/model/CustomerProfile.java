package com.greenlink.shopcore.domain.customer.model;

import com.greenlink.shopcore.domain.order.model.PaymentTerms;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 고객 거래처 정보(#1095). 빈 값은 null, 사업자번호는 숫자만 10자리. segment 가 없으면 PERSONAL.
 */
public record CustomerProfile(ShopCustomerSegment segment, String companyName, String contactName, String bizNo,
                              String email, PaymentTerms paymentTerms) {

    public static final CustomerProfile EMPTY =
        new CustomerProfile(ShopCustomerSegment.PERSONAL, null, null, null, null, null);
    static final int COMPANY_MAX = 100;
    static final int CONTACT_MAX = 50;
    static final int EMAIL_MAX = 100;
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    /** 앞뒤 공백 정리·검증한 새 값. 길이·형식이 맞지 않으면 SHOP_CUSTOMER_003 */
    public CustomerProfile normalize() {
        String company = text(companyName, COMPANY_MAX);
        String contact = text(contactName, CONTACT_MAX);
        String mail = text(email, EMAIL_MAX);
        if (mail != null && !EMAIL.matcher(mail).matches()) {
            throw invalid();
        }
        String biz = null;
        if (bizNo != null && !bizNo.isBlank()) {
            biz = bizNo.replaceAll("[\\s-]", "");
            if (!biz.matches("\\d{10}")) {
                throw invalid();
            }
        }
        return new CustomerProfile(segment == null ? ShopCustomerSegment.PERSONAL : segment, company, contact, biz,
            mail, paymentTerms);
    }

    /** 바뀐 항목 이름(감사 로그용 — 값은 남기지 않는다) */
    List<String> changedLabels(CustomerProfile next) {
        List<String> out = new ArrayList<>();
        if (segment != next.segment) out.add("구분");
        if (!Objects.equals(companyName, next.companyName)) out.add("회사명");
        if (!Objects.equals(contactName, next.contactName)) out.add("담당자");
        if (!Objects.equals(bizNo, next.bizNo)) out.add("사업자번호");
        if (!Objects.equals(email, next.email)) out.add("이메일");
        if (paymentTerms != next.paymentTerms) out.add("결제조건");
        return out;
    }

    private static String text(String raw, int max) {
        if (raw == null) {
            return null;
        }
        String v = raw.strip();
        if (v.length() > max) {
            throw invalid();
        }
        return v.isEmpty() ? null : v;
    }

    private static ShopBusinessException invalid() {
        return new ShopBusinessException(ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
    }
}
