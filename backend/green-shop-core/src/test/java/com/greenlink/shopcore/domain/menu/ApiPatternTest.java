package com.greenlink.shopcore.domain.menu;

import com.greenlink.shopcore.domain.menu.model.ApiPattern;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApiPatternTest {

    @Test
    void 메서드_없으면_모든_메서드에_맞는다() {
        ApiPattern p = ApiPattern.parse("/api/brands/*/customers/**");
        assertThat(p.matches("GET", "/api/brands/1/customers")).isTrue();
        assertThat(p.matches("PUT", "/api/brands/1/customers/55/memo")).isTrue();
        assertThat(p.matches("GET", "/api/brands/1/orders")).isFalse();
        assertThat(p.toString()).isEqualTo("/api/brands/*/customers/**");
    }

    @Test
    void 메서드를_주면_그_메서드만_맞고_대소문자는_정규화한다() {
        ApiPattern p = ApiPattern.parse("  get   /api/brands/*/dashboard ");
        assertThat(p.toString()).isEqualTo("GET /api/brands/*/dashboard");
        assertThat(p.matches("GET", "/api/brands/3/dashboard")).isTrue();
        assertThat(p.matches("POST", "/api/brands/3/dashboard")).isFalse();
    }

    @Test
    void 별표_하나는_한_칸만() {
        ApiPattern p = ApiPattern.parse("/api/brands/*");
        assertThat(p.matches("PATCH", "/api/brands/5")).isTrue();
        assertThat(p.matches("GET", "/api/brands/5/orders")).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "brands", "/brands/*", "GET", "FETCH /api/x", "GET /api/x extra",
        "/api/auth/login", "/api/shop/brands/*/orders", "/api//x", "/api/x?y=1", "/api/<x>"})
    void 잘못된_패턴은_거부한다(String raw) {
        assertThatThrownBy(() -> ApiPattern.parse(raw)).isInstanceOf(ShopBusinessException.class);
    }

    @Test
    void 너무_긴_패턴은_거부한다() {
        assertThatThrownBy(() -> ApiPattern.parse("/api/" + "a".repeat(200))).isInstanceOf(ShopBusinessException.class);
    }
}
