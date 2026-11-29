package com.greenlink.core.domain.integration;

import com.greenlink.core.domain.integration.model.CompanyIntegration;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyIntegrationTest {

    @Test
    void 빈_발신번호는_null로_저장된다() {
        CompanyIntegration ci = CompanyIntegration.create(1L, "MESSAGEME", "key", "  ", null);
        assertThat(ci.getSenderNumber()).isNull();
    }

    @Test
    void 수정할_때도_빈_발신번호는_null이_된다() {
        CompanyIntegration ci = CompanyIntegration.create(1L, "MESSAGEME", "key", "01011112222", null);
        ci.update("MESSAGEME", "key", "", null);
        assertThat(ci.getSenderNumber()).isNull();
    }

    @Test
    void 발신번호_앞뒤_공백은_제거된다() {
        CompanyIntegration ci = CompanyIntegration.create(1L, "MESSAGEME", "key", " 01011112222 ", null);
        assertThat(ci.getSenderNumber()).isEqualTo("01011112222");
    }
}
