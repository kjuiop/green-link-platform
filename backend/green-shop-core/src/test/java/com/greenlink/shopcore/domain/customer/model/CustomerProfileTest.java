package com.greenlink.shopcore.domain.customer.model;

import com.greenlink.shopcore.domain.order.model.PaymentTerms;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomerProfileTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 10, 0);

    private static void assertCode(Runnable r, ShopErrorCode code) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    private static CustomerProfile business(String bizNo, String email) {
        return CustomerProfile.basic(ShopCustomerSegment.BUSINESS, " 한빛건설(주) ", " 김과장 ", bizNo, email,
            PaymentTerms.MONTHLY);
    }

    @Test
    void 정리하면_공백을_지우고_빈값은_null_사업자번호는_숫자만_남긴다() {
        CustomerProfile p = business("123-45-67890", " a@b.co ").normalize();

        assertThat(p).isEqualTo(CustomerProfile.basic(ShopCustomerSegment.BUSINESS, "한빛건설(주)", "김과장",
            "1234567890", "a@b.co", PaymentTerms.MONTHLY));
        assertThat(CustomerProfile.basic(null, " ", "", null, " ", null).normalize()).isEqualTo(CustomerProfile.EMPTY);
    }

    @Test
    void 사업자번호가_10자리가_아니거나_이메일_형식이_틀리거나_길면_거부한다() {
        assertCode(() -> business("123-45-6789", null).normalize(), ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
        assertCode(() -> business("12345abcde", null).normalize(), ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
        assertCode(() -> business(null, "a@b").normalize(), ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
        assertCode(() -> CustomerProfile.basic(null, "가".repeat(101), null, null, null, null).normalize(),
            ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
        assertCode(() -> CustomerProfile.basic(null, null, "가".repeat(51), null, null, null).normalize(),
            ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
    }

    @Test
    void 전화번호는_숫자만_남기고_휴대폰과_유선을_받고_형식이_틀리면_거부한다() {
        assertThat(CustomerPhone.normalize("02-555-1234")).isEqualTo("025551234");
        assertThat(CustomerPhone.normalize("010-1234-5678")).isEqualTo("01012345678");
        assertThat(CustomerPhone.normalize("031 123 4567")).isEqualTo("0311234567");
        for (String bad : new String[]{null, "", "1234567890", "0212", "010123456789"}) {
            assertCode(() -> CustomerPhone.normalize(bad), ShopErrorCode.CUSTOMER_PHONE_FIELD_INVALID);
        }
    }

    @Test
    void 직원_등록_고객은_비회원이고_이름이_필수이며_등록자를_남긴다() {
        ShopCustomer c = ShopCustomer.registered(1L, 7L, "025551234", " 한빛건설 ", business(null, null), 9L, "김직원",
            NOW);

        assertThat(c.getType()).isEqualTo(ShopCustomerType.GUEST);
        assertThat(c.getName()).isEqualTo("한빛건설");
        assertThat(c.getProfile().companyName()).isEqualTo("한빛건설(주)");
        assertThat(c.getLastOrderAt()).isNull();
        assertThat(c.getProfileUpdatedByName()).isEqualTo("김직원");
        assertThat(c.getProfileUpdatedAt()).isEqualTo(NOW);
        assertCode(() -> ShopCustomer.registered(1L, 7L, "025551234", " ", CustomerProfile.EMPTY, 9L, null, NOW),
            ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
    }

    @Test
    void 정보를_수정하면_바뀐_항목_이름만_돌려주고_안_바뀌면_빈_목록이다() {
        ShopCustomer c = ShopCustomer.registered(1L, 7L, "025551234", "한빛건설", business("1234567890", null), 9L,
            "김직원", NOW);

        List<String> changes = c.updateProfile("한빛건설 본사", CustomerProfile.basic(ShopCustomerSegment.PERSONAL,
            "한빛건설(주)", "김과장", "1234567890", "a@b.co", PaymentTerms.TRANSFER), 10L, "박직원", NOW.plusDays(1));

        assertThat(changes).containsExactly("이름", "구분", "이메일", "결제조건");
        assertThat(c.getProfileUpdatedByName()).isEqualTo("박직원");
        assertThat(c.updateProfile("한빛건설 본사", c.getProfile(), 11L, "최직원", NOW.plusDays(2))).isEmpty();
        assertThat(c.getProfileUpdatedByName()).isEqualTo("박직원");
    }

    @Test
    void 회원은_직원이_이름을_바꾸지_않는다() {
        ShopCustomer member = ShopCustomer.restore(5L, 1L, 7L, "01012345678", "홍길동", ShopCustomerType.MEMBER, null,
            null, null, null, NOW, NOW);

        List<String> changes = member.updateProfile("다른이름", business(null, null), 9L, "김직원", NOW);

        assertThat(member.getName()).isEqualTo("홍길동");
        assertThat(changes).doesNotContain("이름").contains("구분", "회사명");
    }

    @Test
    void 직원이_정보를_저장한_비회원은_주문으로_이름이_바뀌지_않고_아니면_예전처럼_바뀐다() {
        ShopCustomer registered = ShopCustomer.registered(1L, 7L, "025551234", "한빛건설", CustomerProfile.EMPTY, 9L,
            null, NOW);
        registered.recordOrder("김대리", NOW.plusDays(1));
        assertThat(registered.getName()).isEqualTo("한빛건설");
        assertThat(registered.getLastOrderAt()).isEqualTo(NOW.plusDays(1));

        ShopCustomer guest = ShopCustomer.guest(1L, 7L, "01012345678", "홍길동", NOW);
        guest.recordOrder("김대리", NOW.plusDays(1));
        assertThat(guest.getName()).isEqualTo("김대리");
    }

    private static CustomerProfile full(PaymentTerms terms, CashReceiptType receiptType, String receiptNumber) {
        return new CustomerProfile(ShopCustomerSegment.BUSINESS, "한빛건설(주)", "김과장", "1234567890", "a@b.co",
            terms, " 06236 ", " 서울 강남구 테헤란로 1 ", " 3층 ", " 도소매 ", " 화훼 ", receiptType, receiptNumber);
    }

    @Test
    void 사업장주소_업태_종목은_공백을_정리하고_우편번호는_숫자_5자리만_받는다() {
        CustomerProfile p = full(PaymentTerms.TAX_INVOICE, null, null).normalize();

        assertThat(p.postalCode()).isEqualTo("06236");
        assertThat(p.bizAddress()).isEqualTo("서울 강남구 테헤란로 1");
        assertThat(p.bizAddressDetail()).isEqualTo("3층");
        assertThat(p.bizType()).isEqualTo("도소매");
        assertThat(p.bizItem()).isEqualTo("화훼");
        assertCode(() -> new CustomerProfile(null, null, null, null, null, null, "1234", null, null, null, null,
            null, null).normalize(), ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
        assertCode(() -> new CustomerProfile(null, null, null, null, null, null, null, "가".repeat(201), null, null,
            null, null, null).normalize(), ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
        assertCode(() -> new CustomerProfile(null, null, null, null, null, null, null, null, null, "가".repeat(51),
            null, null, null).normalize(), ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
    }

    @Test
    void 현금영수증은_구분이_필수이고_소득공제는_휴대폰_지출증빙은_사업자번호를_받는다() {
        CustomerProfile deduction = full(PaymentTerms.CASH_RECEIPT, CashReceiptType.INCOME_DEDUCTION, "010-1234-5678")
            .normalize();
        assertThat(deduction.cashReceiptNumber()).isEqualTo("01012345678");
        CustomerProfile proof = full(PaymentTerms.CASH_RECEIPT, CashReceiptType.EXPENSE_PROOF, "123-45-67890")
            .normalize();
        assertThat(proof.cashReceiptNumber()).isEqualTo("1234567890");
        assertThat(full(PaymentTerms.CASH_RECEIPT, CashReceiptType.EXPENSE_PROOF, " ").normalize().cashReceiptNumber())
            .isNull();

        assertCode(() -> full(PaymentTerms.CASH_RECEIPT, null, null).normalize(),
            ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
        assertCode(() -> full(PaymentTerms.CASH_RECEIPT, CashReceiptType.INCOME_DEDUCTION, "02-555-1234").normalize(),
            ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
        assertCode(() -> full(PaymentTerms.CASH_RECEIPT, CashReceiptType.EXPENSE_PROOF, "01012345678").normalize(),
            ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
    }

    @Test
    void 현금영수증이_아니면_현금영수증_구분과_번호를_비운다() {
        CustomerProfile p = full(PaymentTerms.TRANSFER, CashReceiptType.INCOME_DEDUCTION, "01012345678").normalize();

        assertThat(p.cashReceiptType()).isNull();
        assertThat(p.cashReceiptNumber()).isNull();
    }

    @Test
    void 화원과_이전_결제조건으로_새로_등록할_수_없다() {
        assertCode(() -> ShopCustomer.registered(1L, 7L, "025551234", "한빛", CustomerProfile.basic(
            ShopCustomerSegment.FLORIST, null, null, null, null, null), 9L, null, NOW),
            ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
        for (PaymentTerms legacy : new PaymentTerms[]{PaymentTerms.IMMEDIATE, PaymentTerms.OTHER}) {
            assertCode(() -> ShopCustomer.registered(1L, 7L, "025551234", "한빛", CustomerProfile.basic(
                ShopCustomerSegment.PERSONAL, null, null, null, null, legacy), 9L, null, NOW),
                ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
        }
    }

    @Test
    void 기존_화원_이전_결제조건_고객은_그_값_그대로면_다른_항목을_고칠_수_있고_새로_바꾸지는_못한다() {
        ShopCustomer florist = ShopCustomer.restore(5L, 1L, 7L, "025551234", "꽃집", ShopCustomerType.GUEST, null, null,
            null, null, NOW, NOW).withProfile(CustomerProfile.basic(ShopCustomerSegment.FLORIST, null, null, null, null,
            PaymentTerms.IMMEDIATE), null, null, null);

        List<String> changes = florist.updateProfile("꽃집", CustomerProfile.basic(ShopCustomerSegment.FLORIST,
            "꽃집(주)", null, null, null, PaymentTerms.IMMEDIATE), 9L, "김직원", NOW);
        assertThat(changes).containsExactly("회사명");

        assertCode(() -> florist.updateProfile("꽃집", CustomerProfile.basic(ShopCustomerSegment.FLORIST, "꽃집(주)",
            null, null, null, PaymentTerms.OTHER), 9L, "김직원", NOW), ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);

        ShopCustomer personal = ShopCustomer.registered(1L, 7L, "025551234", "한빛", CustomerProfile.EMPTY, 9L, null,
            NOW);
        assertCode(() -> personal.updateProfile("한빛", CustomerProfile.basic(ShopCustomerSegment.FLORIST, null, null,
            null, null, null), 9L, null, NOW), ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
    }

    @Test
    void 사업자정보와_현금영수증이_바뀌면_항목_이름을_돌려준다() {
        ShopCustomer c = ShopCustomer.registered(1L, 7L, "025551234", "한빛건설", full(PaymentTerms.TAX_INVOICE, null,
            null), 9L, "김직원", NOW);

        List<String> changes = c.updateProfile("한빛건설", new CustomerProfile(ShopCustomerSegment.BUSINESS,
            "한빛건설(주)", "김과장", "1234567890", "a@b.co", PaymentTerms.CASH_RECEIPT, "06236", "서울 강남구 테헤란로 2",
            "3층", "서비스", "화훼", CashReceiptType.EXPENSE_PROOF, "1234567890"), 10L, "박직원", NOW);

        assertThat(changes).containsExactly("사업장주소", "업태", "결제조건", "현금영수증");
    }

    @Test
    void 사업장주소와_업태_종목은_있는_값만_한_줄로_합친다() {
        CustomerProfile both = full(PaymentTerms.TAX_INVOICE, null, null).normalize();
        assertThat(both.fullBizAddress()).isEqualTo("서울 강남구 테헤란로 1 3층");
        assertThat(both.bizTypeAndItem()).isEqualTo("도소매 / 화훼");

        assertThat(CustomerProfile.EMPTY.fullBizAddress()).isNull();
        assertThat(CustomerProfile.EMPTY.bizTypeAndItem()).isNull();
        CustomerProfile partial = new CustomerProfile(null, null, null, null, null, null, null, null, "3층", null, "화훼",
            null, null);
        assertThat(partial.fullBizAddress()).isEqualTo("3층");
        assertThat(partial.bizTypeAndItem()).isEqualTo("화훼");
    }
}
