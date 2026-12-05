package com.greenlink.shop.global.exception;

import org.junit.jupiter.api.Test;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void 없는_주소는_404_NOT_FOUND() {
        var res = handler.handleException(new org.springframework.web.servlet.resource.NoResourceFoundException(
            org.springframework.http.HttpMethod.GET, "/api/nope", "api/nope"));
        org.assertj.core.api.Assertions.assertThat(res.getStatusCode().value()).isEqualTo(404);
        org.assertj.core.api.Assertions.assertThat(res.getBody().code()).isEqualTo("NOT_FOUND");
    }

    @Test
    void 지원하지_않는_메서드는_405() {
        var res = handler.handleException(new org.springframework.web.HttpRequestMethodNotSupportedException("POST"));
        org.assertj.core.api.Assertions.assertThat(res.getStatusCode().value()).isEqualTo(405);
        org.assertj.core.api.Assertions.assertThat(res.getBody().code()).isEqualTo("METHOD_NOT_ALLOWED");
    }

    @Test
    void 필수_파라미터_누락은_400() {
        var res = handler.handleException(
            new org.springframework.web.bind.MissingServletRequestParameterException("page", "int"));
        org.assertj.core.api.Assertions.assertThat(res.getStatusCode().value()).isEqualTo(400);
        org.assertj.core.api.Assertions.assertThat(res.getBody().code()).isEqualTo("INVALID_PARAM");
    }

    @Test
    void 파라미터_형식_오류는_400() {
        var e = new org.springframework.web.method.annotation.MethodArgumentTypeMismatchException(
            "abc", Long.class, "id", null, new NumberFormatException("abc"));
        var res = handler.handleTypeMismatch(e);
        org.assertj.core.api.Assertions.assertThat(res.getStatusCode().value()).isEqualTo(400);
        org.assertj.core.api.Assertions.assertThat(res.getBody().code()).isEqualTo("INVALID_PARAM");
    }

    @Test
    void 유니크_충돌은_409() {
        var res = handler.handleDataIntegrity(new org.springframework.dao.DataIntegrityViolationException("dup"));
        org.assertj.core.api.Assertions.assertThat(res.getStatusCode().value()).isEqualTo(409);
        org.assertj.core.api.Assertions.assertThat(res.getBody().code()).isEqualTo("CONFLICT");
    }

    @Test
    void 그_외_오류는_500() {
        var res = handler.handleException(new IllegalStateException("boom"));
        org.assertj.core.api.Assertions.assertThat(res.getStatusCode().value()).isEqualTo(500);
        org.assertj.core.api.Assertions.assertThat(res.getBody().code()).isEqualTo("INTERNAL_SERVER_ERROR");
    }

}
