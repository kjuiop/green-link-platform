package com.greenlink.shopcore.domain.customer.model;

import com.greenlink.shopcore.domain.order.model.PaymentTerms;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 고객 거래처 정보(#1095, #1138). 빈 값은 null, 사업자번호는 숫자만 10자리. segment 가 없으면 PERSONAL.
 * 현금영수증 구분·번호는 결제조건이 현금영수증일 때만 남는다. 카드 정보는 어떤 경우에도 담지 않는다.
 */
@SuppressWarnings("java:S107")
public record CustomerProfile(ShopCustomerSegment segment, String companyName, String contactName, String bizNo,
                              String email, PaymentTerms paymentTerms, String postalCode, String bizAddress,
                              String bizAddressDetail, String bizType, String bizItem,
                              CashReceiptType cashReceiptType, String cashReceiptNumber) {

    public static final CustomerProfile EMPTY = new CustomerProfile(ShopCustomerSegment.PERSONAL, null, null, null,
        null, null, null, null, null, null, null, null, null);
    static final int COMPANY_MAX = 100;
    static final int CONTACT_MAX = 50;
    static final int EMAIL_MAX = 100;
    static final int ADDRESS_MAX = 200;
    static final int ADDRESS_DETAIL_MAX = 100;
    static final int BIZ_TYPE_MAX = 50;
    static final int BIZ_ITEM_MAX = 50;
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern POSTAL = Pattern.compile("^\\d{5}$");
    private static final Pattern MOBILE = Pattern.compile("^01\\d{8,9}$");
    private static final Pattern BIZ_NO = Pattern.compile("^\\d{10}$");

    /** 사업자 정보 없이 구분·결제조건만(테스트·기존 호출부 편의) */
    public static CustomerProfile basic(ShopCustomerSegment segment, String companyName, String contactName,
                                        String bizNo, String email, PaymentTerms paymentTerms) {
        return new CustomerProfile(segment, companyName, contactName, bizNo, email, paymentTerms, null, null, null,
            null, null, null, null);
    }

    /** 앞뒤 공백 정리·검증한 새 값. 길이·형식이 맞지 않으면 SHOP_CUSTOMER_003 */
    public CustomerProfile normalize() {
        String company = text(companyName, COMPANY_MAX);
        String contact = text(contactName, CONTACT_MAX);
        String mail = text(email, EMAIL_MAX);
        if (mail != null && !EMAIL.matcher(mail).matches()) {
            throw invalid();
        }
        String biz = digitsOrNull(bizNo);
        if (biz != null && !BIZ_NO.matcher(biz).matches()) {
            throw invalid();
        }
        String postal = digitsOrNull(postalCode);
        if (postal != null && !POSTAL.matcher(postal).matches()) {
            throw invalid();
        }
        CashReceiptType receiptType = null;
        String receiptNumber = null;
        if (paymentTerms == PaymentTerms.CASH_RECEIPT) {
            if (cashReceiptType == null) {
                throw invalid();
            }
            receiptType = cashReceiptType;
            receiptNumber = digitsOrNull(cashReceiptNumber);
            Pattern rule = receiptType == CashReceiptType.INCOME_DEDUCTION ? MOBILE : BIZ_NO;
            if (receiptNumber != null && !rule.matcher(receiptNumber).matches()) {
                throw invalid();
            }
        }
        return new CustomerProfile(segment == null ? ShopCustomerSegment.PERSONAL : segment, company, contact, biz,
            mail, paymentTerms, postal, text(bizAddress, ADDRESS_MAX), text(bizAddressDetail, ADDRESS_DETAIL_MAX),
            text(bizType, BIZ_TYPE_MAX), text(bizItem, BIZ_ITEM_MAX), receiptType, receiptNumber);
    }

    /**
     * 새로 고를 수 없는 값(화원·이전 결제조건)은 지금 저장된 값 그대로일 때만 허용한다(#1138).
     * 등록이면 current 에 {@link #EMPTY} 를 넘긴다.
     */
    void requireSelectable(CustomerProfile current) {
        if (!segment.selectable() && segment != current.segment) {
            throw invalid();
        }
        if (paymentTerms != null && !paymentTerms.selectable() && paymentTerms != current.paymentTerms) {
            throw invalid();
        }
    }

    /** 사업장 주소 + 상세주소 한 줄(둘 다 없으면 null). 청구서 화면·엑셀이 같이 쓴다 */
    public String fullBizAddress() {
        if (bizAddress == null) {
            return bizAddressDetail;
        }
        return bizAddressDetail == null ? bizAddress : bizAddress + " " + bizAddressDetail;
    }

    /** 업태 / 종목 한 줄(둘 다 없으면 null) */
    public String bizTypeAndItem() {
        if (bizType == null) {
            return bizItem;
        }
        return bizItem == null ? bizType : bizType + " / " + bizItem;
    }

    /** 바뀐 항목 이름(감사 로그용 — 값은 남기지 않는다) */
    List<String> changedLabels(CustomerProfile next) {
        List<String> out = new ArrayList<>();
        if (segment != next.segment) out.add("구분");
        if (!Objects.equals(companyName, next.companyName)) out.add("회사명");
        if (!Objects.equals(contactName, next.contactName)) out.add("담당자");
        if (!Objects.equals(bizNo, next.bizNo)) out.add("사업자번호");
        if (!Objects.equals(postalCode, next.postalCode) || !Objects.equals(bizAddress, next.bizAddress)
            || !Objects.equals(bizAddressDetail, next.bizAddressDetail)) out.add("사업장주소");
        if (!Objects.equals(bizType, next.bizType)) out.add("업태");
        if (!Objects.equals(bizItem, next.bizItem)) out.add("종목");
        if (!Objects.equals(email, next.email)) out.add("이메일");
        if (paymentTerms != next.paymentTerms) out.add("결제조건");
        if (cashReceiptType != next.cashReceiptType || !Objects.equals(cashReceiptNumber, next.cashReceiptNumber)) {
            out.add("현금영수증");
        }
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

    private static String digitsOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.replaceAll("[\\s-]", "");
    }

    private static ShopBusinessException invalid() {
        return new ShopBusinessException(ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
    }
}
