package com.greenlink.shopcore.domain.phoneverification.model;

import com.greenlink.shopcore.domain.phoneverification.model.PhoneVerification.ConfirmResult;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class PhoneVerificationTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 10, 0);

    private PhoneVerification issued() {
        return PhoneVerification.issue(1L, "01012345678", "123456", "salt", NOW);
    }

    @Test
    void 인증번호_원문은_저장하지_않는다() {
        PhoneVerification v = issued();
        assertThat(v.getCodeHash()).doesNotContain("123456").hasSize(64);
        assertThat(v.getExpiresAt()).isEqualTo(NOW.plusMinutes(3));
    }

    @Test
    void 맞는_번호면_인증되고_토큰_해시와_10분_만료가_생긴다() {
        PhoneVerification v = issued();

        assertThat(v.confirm("123456", "token", NOW.plusMinutes(2))).isEqualTo(ConfirmResult.CONFIRMED);

        assertThat(v.getVerifiedAt()).isEqualTo(NOW.plusMinutes(2));
        assertThat(v.getTokenHash()).isEqualTo(PhoneVerification.sha256("token"));
        assertThat(v.getTokenExpiresAt()).isEqualTo(NOW.plusMinutes(12));
    }

    @Test
    void 틀리면_시도_횟수가_늘고_다섯_번째에_차단된다() {
        PhoneVerification v = issued();
        for (int i = 1; i <= 4; i++) {
            assertThat(v.confirm("000000", "t", NOW)).isEqualTo(ConfirmResult.MISMATCH);
            assertThat(v.getAttempts()).isEqualTo(i);
        }
        assertThat(v.confirm("000000", "t", NOW)).isEqualTo(ConfirmResult.ATTEMPTS_EXCEEDED);
        // 차단 뒤에는 맞는 번호도 거부
        assertThat(v.confirm("123456", "t", NOW)).isEqualTo(ConfirmResult.ATTEMPTS_EXCEEDED);
        assertThat(v.getVerifiedAt()).isNull();
    }

    @Test
    void 삼분이_지나면_맞는_번호도_만료다() {
        PhoneVerification v = issued();
        assertThat(v.confirm("123456", "t", NOW.plusMinutes(3))).isEqualTo(ConfirmResult.EXPIRED);
        assertThat(v.getVerifiedAt()).isNull();
        assertThat(v.getAttempts()).isZero();
    }

    @Test
    void 이미_인증한_건은_다시_토큰을_주지_않는다() {
        PhoneVerification v = issued();
        v.confirm("123456", "first", NOW);
        assertThat(v.confirm("123456", "second", NOW)).isEqualTo(ConfirmResult.ALREADY_CONFIRMED);
        assertThat(v.getTokenHash()).isEqualTo(PhoneVerification.sha256("first"));
    }

    @Test
    void 토큰은_같은_브랜드_같은_번호에_10분_안에_한_번만_쓸_수_있다() {
        PhoneVerification v = issued();
        assertThat(v.canConsume(1L, "01012345678", NOW)).isFalse(); // 인증 전
        v.confirm("123456", "t", NOW);

        assertThat(v.canConsume(2L, "01012345678", NOW)).isFalse();
        assertThat(v.canConsume(1L, "01099998888", NOW)).isFalse();
        assertThat(v.canConsume(1L, "01012345678", NOW.plusMinutes(10))).isFalse();
        assertThat(v.canConsume(1L, "01012345678", NOW.plusMinutes(9))).isTrue();

        v.consume(NOW.plusMinutes(9));
        assertThat(v.canConsume(1L, "01012345678", NOW.plusMinutes(9))).isFalse();
    }
}
