package com.greenlink.shopcore.domain.phoneverification.model;

import com.greenlink.shopcore.domain.phoneverification.model.PhoneVerification.Rejection;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class PhoneVerificationTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 10, 0);

    private PhoneVerification issued() {
        return PhoneVerification.issue(1L, "01012345678", "123456", "salt", NOW);
    }

    private PhoneVerification with(int attempts, LocalDateTime verifiedAt, LocalDateTime tokenExpiresAt, LocalDateTime consumedAt) {
        PhoneVerification v = issued();
        return PhoneVerification.restore(1L, 1L, v.getPhone(), v.getCodeSalt(), v.getCodeHash(), v.getExpiresAt(),
            attempts, verifiedAt, verifiedAt == null ? null : "hash", tokenExpiresAt, consumedAt, NOW);
    }

    @Test
    void 인증번호_원문은_저장하지_않고_3분_뒤_만료된다() {
        PhoneVerification v = issued();
        assertThat(v.getCodeHash()).doesNotContain("123456").hasSize(64);
        assertThat(v.getExpiresAt()).isEqualTo(NOW.plusMinutes(3));
    }

    @Test
    void 같은_번호라도_salt가_다르면_해시가_다르다() {
        PhoneVerification other = PhoneVerification.issue(1L, "01012345678", "123456", "salt2", NOW);
        assertThat(other.getCodeHash()).isNotEqualTo(issued().getCodeHash());
    }

    @Test
    void 맞는_번호만_일치한다() {
        PhoneVerification v = issued();
        assertThat(v.matches("123456")).isTrue();
        assertThat(v.matches("000000")).isFalse();
        assertThat(v.matches(null)).isFalse();
    }

    @Test
    void 발급_직후에는_확인할_수_있다() {
        assertThat(issued().precheck(NOW.plusMinutes(2))).isNull();
    }

    @Test
    void 삼분이_지나면_만료다() {
        assertThat(issued().precheck(NOW.plusMinutes(3))).isEqualTo(Rejection.EXPIRED);
    }

    @Test
    void 다섯_번_시도하면_차단된다() {
        assertThat(with(4, null, null, null).precheck(NOW)).isNull();
        assertThat(with(5, null, null, null).precheck(NOW)).isEqualTo(Rejection.ATTEMPTS_EXCEEDED);
    }

    @Test
    void 이미_인증한_건은_다시_확인하지_않는다() {
        assertThat(with(1, NOW, NOW.plusMinutes(10), null).precheck(NOW)).isEqualTo(Rejection.ALREADY_CONFIRMED);
    }

    @Test
    void 토큰은_같은_브랜드_같은_번호에_10분_안에_소진_전에만_쓸_수_있다() {
        assertThat(issued().canConsume(1L, "01012345678", NOW)).isFalse(); // 인증 전
        PhoneVerification v = with(1, NOW, NOW.plusMinutes(10), null);

        assertThat(v.canConsume(2L, "01012345678", NOW)).isFalse();
        assertThat(v.canConsume(1L, "01099998888", NOW)).isFalse();
        assertThat(v.canConsume(1L, "01012345678", NOW.plusMinutes(10))).isFalse();
        assertThat(v.canConsume(1L, "01012345678", NOW.plusMinutes(9))).isTrue();
        assertThat(with(1, NOW, NOW.plusMinutes(10), NOW).canConsume(1L, "01012345678", NOW)).isFalse();
    }
}
