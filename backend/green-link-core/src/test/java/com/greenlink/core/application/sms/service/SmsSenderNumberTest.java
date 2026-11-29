package com.greenlink.core.application.sms.service;

import com.greenlink.core.domain.company.port.CompanyRepository;
import com.greenlink.core.domain.integration.model.CompanyIntegration;
import com.greenlink.core.domain.integration.port.CompanyIntegrationRepository;
import com.greenlink.core.domain.order.model.Order;
import com.greenlink.core.domain.order.port.OrderRepository;
import com.greenlink.core.domain.sms.model.MessageChannel;
import com.greenlink.core.domain.sms.model.SmsMessage;
import com.greenlink.core.domain.sms.model.SmsMessageType;
import com.greenlink.core.domain.sms.model.SmsResult;
import com.greenlink.core.domain.sms.model.SmsStatus;
import com.greenlink.core.domain.sms.port.SmsClient;
import com.greenlink.core.domain.sms.port.SmsClientFactory;
import com.greenlink.core.domain.sms.port.SmsMessageRepository;
import com.greenlink.core.domain.smssettings.model.SmsSettings;
import com.greenlink.core.domain.smssettings.port.SmsSettingsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SmsSenderNumberTest {

    @Mock OrderRepository orderRepository;
    @Mock SmsMessageRepository smsMessageRepository;
    @Mock SmsClient smsClient;
    @Mock SmsClientFactory smsClientFactory;
    @Mock CompanyIntegrationRepository companyIntegrationRepository;
    @Mock CompanyRepository companyRepository;
    @Mock SmsSettingsRepository smsSettingsRepository;
    @Mock Order order;
    @Mock SmsSettings settings;

    SmsService smsService;

    @BeforeEach
    void setUp() {
        smsService = new SmsService(orderRepository, smsMessageRepository, smsClientFactory,
                smsSettingsRepository, companyIntegrationRepository, companyRepository);
        SmsMessage failed = SmsMessage.of(10L, 1L, null, "01012345678", "old", SmsStatus.FAIL, "155",
                null, null, "img1", SmsMessageType.DELIVERY, MessageChannel.SMS, null, false);
        given(smsMessageRepository.findById(10L)).willReturn(Optional.of(failed));
        given(orderRepository.findById(1L)).willReturn(Optional.of(order));
        given(order.getOrderingCompanyId()).willReturn(5L);
        given(smsSettingsRepository.get()).willReturn(settings);
        given(settings.resolveTemplate(any())).willReturn("template");
    }

    private void integrationWithFallback(String provider, String senderNumber) {
        given(settings.getProvider()).willReturn("ALIGO");
        integration(provider, senderNumber);
    }

    private void integration(String provider, String senderNumber) {
        given(companyIntegrationRepository.findByCompanyId(5L)).willReturn(Optional.of(
                CompanyIntegration.of(1L, 5L, provider, "key", senderNumber, null, false, null, null, null, null)));
    }

    @Test
    void 연동_발신번호가_비어있고_제공사가_같으면_시스템_발신번호로_발송한다() {
        integrationWithFallback("ALIGO", "");
        given(settings.getSenderNumber()).willReturn("01000000000");
        given(smsClientFactory.getByProvider("ALIGO")).willReturn(smsClient);
        given(smsClient.send(any(), any(), any(), any(), any(), any(), any())).willReturn(new SmsResult(true, "m", null));

        smsService.resendMessage(10L);

        verify(smsClient).send(any(), any(), any(), eq("01000000000"), any(), any(), any());
    }

    @Test
    void 연동_발신번호가_비어있고_제공사가_다르면_제공사_호출없이_발신번호_미설정으로_실패한다() {
        integrationWithFallback("MESSAGEME", "");

        smsService.resendMessage(10L);

        ArgumentCaptor<SmsMessage> captor = ArgumentCaptor.forClass(SmsMessage.class);
        verify(smsMessageRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(SmsStatus.FAIL);
        assertThat(captor.getValue().getFailReason()).isEqualTo("발신번호 미설정 (회사 연동 설정 확인)");
        verify(smsClientFactory, never()).getByProvider(any());
    }

    @Test
    void 연동_발신번호가_null이고_제공사가_다르면_발신번호_미설정으로_실패한다() {
        integrationWithFallback("MESSAGEME", null);

        smsService.resendMessage(10L);

        ArgumentCaptor<SmsMessage> captor = ArgumentCaptor.forClass(SmsMessage.class);
        verify(smsMessageRepository).save(captor.capture());
        assertThat(captor.getValue().getFailReason()).isEqualTo("발신번호 미설정 (회사 연동 설정 확인)");
    }

    @Test
    void 연동_발신번호가_있으면_그_번호로_발송한다() {
        integration("MESSAGEME", " 01011112222 ");
        given(smsClientFactory.getByProvider("MESSAGEME")).willReturn(smsClient);
        given(smsClient.sendWithCredentials(any(), any(), any(), any(), any(), any(), any()))
                .willReturn(new SmsResult(true, "m", null));

        smsService.resendMessage(10L);

        verify(smsClient).sendWithCredentials(eq("key"), eq("01011112222"), any(), any(), any(), any(), any());
    }
}
