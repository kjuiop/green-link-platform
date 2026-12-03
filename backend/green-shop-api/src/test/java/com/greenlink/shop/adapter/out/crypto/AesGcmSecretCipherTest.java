package com.greenlink.shop.adapter.out.crypto;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AesGcmSecretCipherTest {

    private static final String KEY_A = Base64.getEncoder().encodeToString(new byte[32]);
    private static final String KEY_B = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes());

    private static void assertUnavailable(Throwable t) {
        assertThat(t).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.AI_UNAVAILABLE));
    }

    @Test
    void 암호화한_값은_복호화하면_원문과_같다() {
        AesGcmSecretCipher cipher = new AesGcmSecretCipher(KEY_A);

        String encrypted = cipher.encrypt("sk-ant-secret-value");

        assertThat(encrypted).startsWith("v1:").doesNotContain("sk-ant-secret-value");
        assertThat(cipher.decrypt(encrypted)).isEqualTo("sk-ant-secret-value");
    }

    @Test
    void 같은_값도_매번_다른_암호문이_나온다() {
        AesGcmSecretCipher cipher = new AesGcmSecretCipher(KEY_A);

        assertThat(cipher.encrypt("same")).isNotEqualTo(cipher.encrypt("same"));
    }

    @Test
    void 다른_키로는_복호화할_수_없다() {
        String encrypted = new AesGcmSecretCipher(KEY_A).encrypt("value");

        assertThatThrownBy(() -> new AesGcmSecretCipher(KEY_B).decrypt(encrypted)).satisfies(AesGcmSecretCipherTest::assertUnavailable);
    }

    @Test
    void 변조된_암호문과_형식이_틀린_값은_복호화에_실패한다() {
        AesGcmSecretCipher cipher = new AesGcmSecretCipher(KEY_A);
        String encrypted = cipher.encrypt("value");
        byte[] raw = Base64.getDecoder().decode(encrypted.substring(3));
        raw[raw.length - 1] ^= 1;
        String tampered = "v1:" + Base64.getEncoder().encodeToString(raw);

        assertThatThrownBy(() -> cipher.decrypt(tampered)).satisfies(AesGcmSecretCipherTest::assertUnavailable);
        assertThatThrownBy(() -> cipher.decrypt("plain-text")).satisfies(AesGcmSecretCipherTest::assertUnavailable);
        assertThatThrownBy(() -> cipher.decrypt("v1:%%%")).satisfies(AesGcmSecretCipherTest::assertUnavailable);
        assertThatThrownBy(() -> cipher.decrypt("v1:AAAA")).satisfies(AesGcmSecretCipherTest::assertUnavailable);
        assertThatThrownBy(() -> cipher.decrypt(null)).satisfies(AesGcmSecretCipherTest::assertUnavailable);
    }

    @Test
    void 마스터_키가_없거나_길이가_틀리면_생성은_되고_사용할_때_실패한다() {
        String shortKey = Base64.getEncoder().encodeToString(new byte[16]);

        for (String bad : new String[] {"", "   ", null, "not-base64!!", shortKey}) {
            AesGcmSecretCipher cipher = new AesGcmSecretCipher(bad);
            assertThatThrownBy(() -> cipher.encrypt("x")).satisfies(AesGcmSecretCipherTest::assertUnavailable);
            assertThatThrownBy(() -> cipher.decrypt("v1:AAAAAAAAAAAAAAAAAAAAAAAA")).satisfies(AesGcmSecretCipherTest::assertUnavailable);
        }
    }
}
