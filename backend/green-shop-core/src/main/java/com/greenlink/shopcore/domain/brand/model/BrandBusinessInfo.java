package com.greenlink.shopcore.domain.brand.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.time.LocalDateTime;

/**
 * 브랜드 사업체 정보(#1121) — 청구서 공급자 칸. 빈 값은 null, 사업자번호·전화는 숫자만.
 * 한 파트너가 브랜드마다 다른 사업자를 쓸 수 있어 브랜드 단위로 둔다.
 */
public record BrandBusinessInfo(Long brandId, String businessName, String ownerName, String bizNo, String address,
                                String phone, String bankName, String bankAccount, String accountHolder,
                                LocalDateTime updatedAt) {

    static final int NAME_MAX = 50;
    static final int ADDRESS_MAX = 200;
    static final int BANK_MAX = 30;
    static final int ACCOUNT_MAX = 50;

    public static BrandBusinessInfo empty(Long brandId) {
        return new BrandBusinessInfo(brandId, null, null, null, null, null, null, null, null, null);
    }

    /** 입력값을 정리·검증해 만든다. 어긋나면 SHOP_BRAND_BIZ_001 */
    public static BrandBusinessInfo of(Long brandId, String businessName, String ownerName, String bizNo, String address,
                                       String phone, String bankName, String bankAccount, String accountHolder,
                                       LocalDateTime updatedAt) {
        String biz = digits(bizNo);
        if (biz != null && biz.length() != 10) {
            throw invalid();
        }
        String tel = digits(phone);
        if (tel != null && (tel.length() < 8 || tel.length() > 11)) {
            throw invalid();
        }
        return new BrandBusinessInfo(brandId, text(businessName, NAME_MAX), text(ownerName, NAME_MAX), biz,
            text(address, ADDRESS_MAX), tel, text(bankName, BANK_MAX), text(bankAccount, ACCOUNT_MAX),
            text(accountHolder, NAME_MAX), updatedAt);
    }

    /** 상호·사업자번호가 둘 다 없으면 비어 있음 — 청구서에 입력 안내를 띄운다 */
    public boolean isEmpty() {
        return businessName == null && bizNo == null;
    }

    private static String text(String v, int max) {
        if (v == null || v.isBlank()) {
            return null;
        }
        String t = v.trim();
        if (t.length() > max) {
            throw invalid();
        }
        return t;
    }

    /** 하이픈·공백을 뺀 숫자. 숫자 말고 다른 글자가 남으면 거부 */
    private static String digits(String v) {
        if (v == null || v.isBlank()) {
            return null;
        }
        String d = v.replaceAll("[\\s-]", "");
        if (!d.matches("\\d+")) {
            throw invalid();
        }
        return d;
    }

    private static ShopBusinessException invalid() {
        return new ShopBusinessException(ShopErrorCode.BRAND_BUSINESS_INFO_INVALID);
    }
}
