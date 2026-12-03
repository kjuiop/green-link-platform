package com.greenlink.shop.adapter.out.crypto;

import com.greenlink.shopcore.application.ai.port.SecretCipher;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/** DB 에 저장하는 시크릿용 AES-256-GCM. 결과 형식은 "v1:" + base64(iv ‖ ciphertext ‖ tag). */
@Component
public class AesGcmSecretCipher implements SecretCipher {

    private static final String VERSION_PREFIX = "v1:";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecureRandom random = new SecureRandom();
    private final SecretKeySpec key;

    public AesGcmSecretCipher(@Value("${shop.secret.key:}") String base64Key) {
        this.key = parseKey(base64Key);
    }

    @Override
    public String encrypt(String plain) {
        requireKey();
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[IV_BYTES + encrypted.length];
            System.arraycopy(iv, 0, out, 0, IV_BYTES);
            System.arraycopy(encrypted, 0, out, IV_BYTES, encrypted.length);
            return VERSION_PREFIX + Base64.getEncoder().encodeToString(out);
        } catch (java.security.GeneralSecurityException e) {
            throw new ShopBusinessException(ShopErrorCode.AI_UNAVAILABLE);
        }
    }

    @Override
    public String decrypt(String cipherText) {
        requireKey();
        if (cipherText == null || !cipherText.startsWith(VERSION_PREFIX)) {
            throw new ShopBusinessException(ShopErrorCode.AI_UNAVAILABLE);
        }
        try {
            byte[] raw = Base64.getDecoder().decode(cipherText.substring(VERSION_PREFIX.length()));
            if (raw.length <= IV_BYTES) {
                throw new ShopBusinessException(ShopErrorCode.AI_UNAVAILABLE);
            }
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, Arrays.copyOfRange(raw, 0, IV_BYTES)));
            return new String(cipher.doFinal(raw, IV_BYTES, raw.length - IV_BYTES), StandardCharsets.UTF_8);
        } catch (java.security.GeneralSecurityException | IllegalArgumentException e) {
            throw new ShopBusinessException(ShopErrorCode.AI_UNAVAILABLE);
        }
    }

    private void requireKey() {
        if (key == null) {
            throw new ShopBusinessException(ShopErrorCode.AI_UNAVAILABLE);
        }
    }

    private static SecretKeySpec parseKey(String base64Key) {
        if (base64Key == null || base64Key.isBlank()) {
            return null;
        }
        try {
            byte[] raw = Base64.getDecoder().decode(base64Key.trim());
            return raw.length == 32 ? new SecretKeySpec(raw, "AES") : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
