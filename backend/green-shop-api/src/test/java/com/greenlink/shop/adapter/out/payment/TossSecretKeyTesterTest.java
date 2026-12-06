package com.greenlink.shop.adapter.out.payment;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class TossSecretKeyTesterTest {

    @Test
    void 키가_맞으면_결제_없음_404도_연결_성공이고_테스트_운영_키를_알려준다() {
        assertThat(TossSecretKeyTester.result(404, "test_gsk_abc").ok()).isTrue();
        assertThat(TossSecretKeyTester.result(404, "test_gsk_abc").message()).contains("테스트 키");
        assertThat(TossSecretKeyTester.result(200, "live_gsk_abc").message()).contains("운영 키");
    }

    @Test
    void 틀린_키와_그_밖의_응답은_실패() {
        assertThat(TossSecretKeyTester.result(401, "test_gsk_abc").ok()).isFalse();
        assertThat(TossSecretKeyTester.result(401, "test_gsk_abc").message()).contains("올바르지 않아요");
        assertThat(TossSecretKeyTester.result(403, "test_gsk_abc").ok()).isFalse();
        assertThat(TossSecretKeyTester.result(500, "test_gsk_abc").ok()).isFalse();
    }

    @Test
    void 인증_헤더는_시크릿키_콜론을_base64로() {
        String header = TossSecretKeyTester.basic("test_gsk_abc");
        assertThat(header).startsWith("Basic ");
        assertThat(new String(Base64.getDecoder().decode(header.substring(6)), StandardCharsets.UTF_8))
            .isEqualTo("test_gsk_abc:");
    }
}
