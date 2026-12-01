package com.greenlink.admin.security;

import com.greenlink.core.global.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InternalSecretVerifierTest {

    @Test
    void 시크릿이_일치하면_통과한다() {
        assertThatCode(() -> new InternalSecretVerifier("s3cret").require("s3cret")).doesNotThrowAnyException();
    }

    @Test
    void 시크릿이_다르거나_없으면_거부한다() {
        InternalSecretVerifier verifier = new InternalSecretVerifier("s3cret");

        assertThatThrownBy(() -> verifier.require("wrong")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> verifier.require(null)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 서버_시크릿이_비어_있으면_어떤_값도_거부한다() {
        assertThatThrownBy(() -> new InternalSecretVerifier("").require("")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> new InternalSecretVerifier("").require("anything")).isInstanceOf(BusinessException.class);
    }
}
