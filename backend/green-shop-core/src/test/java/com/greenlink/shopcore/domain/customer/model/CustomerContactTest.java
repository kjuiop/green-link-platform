package com.greenlink.shopcore.domain.customer.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomerContactTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 25, 10, 0);

    @Test
    void 이름_번호_메모를_정리해_만든다() {
        CustomerContact c = CustomerContact.create(1L, 5L, "  김대리 ", "010-1234-5678", "  총무팀 ", NOW);
        assertThat(c.getName()).isEqualTo("김대리");
        assertThat(c.getPhone()).isEqualTo("01012345678");
        assertThat(c.getMemo()).isEqualTo("총무팀");
        assertThat(c.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void 유선번호도_되고_빈_메모는_null() {
        CustomerContact c = CustomerContact.create(1L, 5L, "대표번호", "02-555-1234", "  ", NOW);
        assertThat(c.getPhone()).isEqualTo("025551234");
        assertThat(c.getMemo()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "1234", "1012345678", "010123456789"})
    void 잘못된_번호는_거부한다(String phone) {
        assertInvalid(() -> CustomerContact.create(1L, 5L, "김대리", phone, null, NOW));
    }

    @Test
    void 이름이_없거나_길면_메모가_길면_거부한다() {
        assertInvalid(() -> CustomerContact.create(1L, 5L, " ", "01012345678", null, NOW));
        assertInvalid(() -> CustomerContact.create(1L, 5L, "가".repeat(51), "01012345678", null, NOW));
        assertInvalid(() -> CustomerContact.create(1L, 5L, "김대리", "01012345678", "가".repeat(101), NOW));
    }

    @Test
    void 바뀐_게_없으면_update_는_false() {
        CustomerContact c = CustomerContact.create(1L, 5L, "김대리", "01012345678", null, NOW);
        assertThat(c.update("김대리 ", "010-1234-5678", "", NOW.plusHours(1))).isFalse();
        assertThat(c.getUpdatedAt()).isEqualTo(NOW);

        assertThat(c.update("김과장", "01012345678", null, NOW.plusHours(1))).isTrue();
        assertThat(c.getName()).isEqualTo("김과장");
        assertThat(c.getUpdatedAt()).isEqualTo(NOW.plusHours(1));
    }

    private static void assertInvalid(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.CUSTOMER_CONTACT_INVALID));
    }
}
