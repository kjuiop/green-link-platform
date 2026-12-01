package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.companyfeature.usecase.CheckCompanyFeatureUseCase;
import com.greenlink.core.domain.companyfeature.model.CompanyFeature;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.shopservice.ShopServiceErrorCode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class ShopOrderingCompanyAllowlistTest {

    private final CheckCompanyFeatureUseCase features = mock(CheckCompanyFeatureUseCase.class);
    private final ShopOrderingCompanyAllowlist allowlist = new ShopOrderingCompanyAllowlist(features);

    @Test
    void SHOP_ORDER_기능이_켜진_회사만_허용한다() {
        given(features.isEnabled(7L, CompanyFeature.SHOP_ORDER)).willReturn(true);
        given(features.isEnabled(8L, CompanyFeature.SHOP_ORDER)).willReturn(false);

        assertThat(allowlist.contains(7L)).isTrue();
        assertThat(allowlist.contains(8L)).isFalse();
        allowlist.require(7L);
    }

    @Test
    void 기능이_꺼진_회사는_SHOPSVC_001로_거절한다() {
        given(features.isEnabled(8L, CompanyFeature.SHOP_ORDER)).willReturn(false);

        assertThatThrownBy(() -> allowlist.require(8L))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ShopServiceErrorCode.ORDERING_COMPANY_NOT_ALLOWED));
    }

    @Test
    void 회사_id가_null이면_거절한다() {
        assertThat(allowlist.contains(null)).isFalse();
        assertThatThrownBy(() -> allowlist.require(null)).isInstanceOf(BusinessException.class);
    }
}
