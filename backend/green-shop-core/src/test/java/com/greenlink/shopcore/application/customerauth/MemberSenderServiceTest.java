package com.greenlink.shopcore.application.customerauth;

import com.greenlink.shopcore.application.customer.service.CustomerSenderQuery;
import com.greenlink.shopcore.application.customerauth.dto.CustomerToken;
import com.greenlink.shopcore.application.customerauth.service.CustomerTokenResolver;
import com.greenlink.shopcore.application.customerauth.service.MemberSenderService;
import com.greenlink.shopcore.domain.customer.model.SenderSuggestion;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class MemberSenderServiceTest {

    private static final CustomerToken TOKEN = new CustomerToken(5L, 1L, Instant.parse("2026-12-25T00:00:00Z"));

    @Mock CustomerTokenResolver tokenResolver;
    @Mock CustomerSenderQuery senderQuery;
    @InjectMocks MemberSenderService service;

    @Test
    void 토큰으로_확인한_본인_고객의_목록만_준다() {
        ShopCustomer member = org.mockito.Mockito.mock(ShopCustomer.class);
        given(member.getBrandId()).willReturn(1L);
        given(member.getId()).willReturn(5L);
        given(tokenResolver.resolve("shop", TOKEN)).willReturn(member);
        var s = new SenderSuggestion("김대리", "01011112222", SenderSuggestion.Source.ORDER);
        given(senderQuery.forCustomer(1L, 5L)).willReturn(List.of(s));

        assertThat(service.mySenders("shop", TOKEN)).containsExactly(s);
    }

    @Test
    void 토큰이_맞지_않으면_목록을_읽지_않는다() {
        given(tokenResolver.resolve("other", TOKEN))
            .willThrow(new ShopBusinessException(ShopErrorCode.CUSTOMER_UNAUTHORIZED));

        assertThatThrownBy(() -> service.mySenders("other", TOKEN)).isInstanceOf(ShopBusinessException.class);
        verifyNoInteractions(senderQuery);
    }
}
