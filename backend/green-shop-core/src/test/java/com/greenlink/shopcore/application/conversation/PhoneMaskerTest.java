package com.greenlink.shopcore.application.conversation;

import com.greenlink.shopcore.application.conversation.support.PhoneMasker;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PhoneMaskerTest {

    @Test
    void 휴대폰_번호는_가운데를_가린다() {
        assertThat(PhoneMasker.mask("01012345678")).isEqualTo("010-****-5678");
        assertThat(PhoneMasker.mask("연락처 010-1234-5678 입니다")).isEqualTo("연락처 010-****-5678 입니다");
        assertThat(PhoneMasker.mask("010 123 4567")).isEqualTo("010-****-4567");
        assertThat(PhoneMasker.mask("{\"phone\":\"011.234.5678\"}")).isEqualTo("{\"phone\":\"011-****-5678\"}");
    }

    @Test
    void 금액_날짜_일반_숫자는_그대로_둔다() {
        String text = "52,000원 · 2026-12-05T09:00 · 주문 S-20261202-ABC234 · 02-1234-5678 · 1010123456789";
        assertThat(PhoneMasker.mask(text)).isEqualTo(text);
        assertThat(PhoneMasker.mask(null)).isNull();
    }
}
