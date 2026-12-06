package com.greenlink.admin.security;

import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.auth.AuthErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** shop → 온우림 서버 간 호출의 공유 시크릿(X-Internal-Secret)을 검증한다. 시크릿이 비어 있으면 모두 거부. */
@Component
public class InternalSecretVerifier {

    private final byte[] secret;

    public InternalSecretVerifier(@Value("${shop.internal.secret:}") String secret) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    public void require(String provided) {
        if (secret.length == 0 || provided == null
                || !MessageDigest.isEqual(secret, provided.getBytes(StandardCharsets.UTF_8))) {
            throw new BusinessException(AuthErrorCode.INTERNAL_ACCESS_DENIED);
        }
    }
}
