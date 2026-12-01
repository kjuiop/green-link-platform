package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.global.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShopOrderingCompanyAllowlistTest {

    @Test
    void 콤마로_구분한_id만_허용한다() {
        ShopOrderingCompanyAllowlist allowlist = new ShopOrderingCompanyAllowlist(" 7, 9 ");

        assertThat(allowlist.contains(7L)).isTrue();
        assertThat(allowlist.contains(9L)).isTrue();
        assertThat(allowlist.contains(8L)).isFalse();
        assertThat(allowlist.contains(null)).isFalse();
    }

    @Test
    void 설정이_비어_있으면_모두_거절한다() {
        ShopOrderingCompanyAllowlist allowlist = new ShopOrderingCompanyAllowlist("");

        assertThat(allowlist.contains(1L)).isFalse();
        assertThatThrownBy(() -> allowlist.require(1L)).isInstanceOf(BusinessException.class);
    }
}
