package com.greenlink.core.application.sms.service;

import com.greenlink.core.domain.company.port.CompanyRepository;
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
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.sms.SmsErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SmsResendTest {

    static final String RECEIVER = "01012345678";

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
    }

    private void stubSendPath() {
        given(orderRepository.findById(1L)).willReturn(Optional.of(order));
        given(order.getOrderingCompanyId()).willReturn(5L);
        given(smsSettingsRepository.get()).willReturn(settings);
        given(settings.resolveTemplate(any())).willReturn("template");
        given(settings.getProvider()).willReturn("ALIGO");
        given(settings.getSenderNumber()).willReturn("01000000000");
        given(smsClientFactory.getByProvider("ALIGO")).willReturn(smsClient);
    }

    private static SmsMessage row(Long id, SmsStatus status, String imageUrl, SmsMessageType type, MessageChannel channel) {
        return SmsMessage.of(id, 1L, null, RECEIVER, "old", status,
                status == SmsStatus.FAIL ? "155" : null, null, "2026-11-20 10:00:00",
                imageUrl, type, channel, null, false);
    }

    private static SmsMessage failedDelivery(Long id, String imageUrl) {
        return row(id, SmsStatus.FAIL, imageUrl, SmsMessageType.DELIVERY, MessageChannel.SMS);
    }

    @Test
    void 단건_재발송에_성공하면_같은_행이_성공으로_갱신되고_실패사유가_지워진다() {
        SmsMessage failed = failedDelivery(10L, "img1");
        given(smsMessageRepository.findById(10L)).willReturn(Optional.of(failed));
        stubSendPath();
        given(smsClient.send(any(), any(), any(), any(), any(), any(), any()))
                .willReturn(new SmsResult(true, "msg-1", null));

        smsService.resendMessage(10L);

        ArgumentCaptor<SmsMessage> captor = ArgumentCaptor.forClass(SmsMessage.class);
        verify(smsMessageRepository, times(1)).save(captor.capture());
        SmsMessage saved = captor.getValue();
        assertThat(saved).isSameAs(failed);
        assertThat(saved.getId()).isEqualTo(10L);
        assertThat(saved.getStatus()).isEqualTo(SmsStatus.SUCCESS);
        assertThat(saved.getFailReason()).isNull();
        assertThat(saved.getAligoMsgId()).isEqualTo("msg-1");
        assertThat(saved.getMessage()).isEqualTo("template");
        assertThat(saved.getCompanyId()).isEqualTo(5L);
        verify(smsClient, times(1)).send(eq(RECEIVER), any(), eq("img1"), any(), any(), any(), any());
    }

    @Test
    void 단건_재발송에_실패하면_같은_행에_새_실패사유가_저장된다() {
        SmsMessage failed = failedDelivery(10L, "img1");
        given(smsMessageRepository.findById(10L)).willReturn(Optional.of(failed));
        stubSendPath();
        given(smsClient.send(any(), any(), any(), any(), any(), any(), any()))
                .willReturn(SmsResult.rejected("발신번호 오류"));

        smsService.resendMessage(10L);

        ArgumentCaptor<SmsMessage> captor = ArgumentCaptor.forClass(SmsMessage.class);
        verify(smsMessageRepository, times(1)).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(10L);
        assertThat(captor.getValue().getStatus()).isEqualTo(SmsStatus.FAIL);
        assertThat(captor.getValue().getFailReason()).isEqualTo("발신번호 오류");
    }

    @Test
    void 이미_성공한_메시지는_재발송할_수_없다() {
        SmsMessage success = row(10L, SmsStatus.SUCCESS, "img1", SmsMessageType.DELIVERY, MessageChannel.SMS);
        given(smsMessageRepository.findById(10L)).willReturn(Optional.of(success));

        assertThatThrownBy(() -> smsService.resendMessage(10L))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(SmsErrorCode.MESSAGE_NOT_RESENDABLE));
        verify(smsClientFactory, never()).getByProvider(any());
        verify(smsMessageRepository, never()).save(any());
    }

    @Test
    void 수주사_알림은_재발송할_수_없다() {
        SmsMessage notify = row(10L, SmsStatus.FAIL, null, SmsMessageType.ORDER_NOTIFY, MessageChannel.SMS);
        given(smsMessageRepository.findById(10L)).willReturn(Optional.of(notify));

        assertThatThrownBy(() -> smsService.resendMessage(10L))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(SmsErrorCode.MESSAGE_NOT_RESENDABLE));
        verify(smsMessageRepository, never()).save(any());
    }

    @Test
    void 알림톡은_재발송할_수_없다() {
        SmsMessage alimtalk = row(10L, SmsStatus.FAIL, null, SmsMessageType.DELIVERY, MessageChannel.ALIMTALK);
        given(smsMessageRepository.findById(10L)).willReturn(Optional.of(alimtalk));

        assertThatThrownBy(() -> smsService.resendMessage(10L))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(SmsErrorCode.MESSAGE_NOT_RESENDABLE));
        verify(smsMessageRepository, never()).save(any());
    }

    @Test
    void 주문이_없는_본인인증_메시지는_재발송할_수_없다() {
        SmsMessage verification = SmsMessage.of(10L, null, null, RECEIVER, "[본인인증] 인증번호 발송",
                SmsStatus.FAIL, "x", null, null, null, SmsMessageType.PHONE_VERIFICATION, MessageChannel.SMS, null, false);
        given(smsMessageRepository.findById(10L)).willReturn(Optional.of(verification));

        assertThatThrownBy(() -> smsService.resendMessage(10L))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(SmsErrorCode.MESSAGE_NOT_RESENDABLE));
    }

    @Test
    void 없는_메시지는_찾을_수_없다는_오류가_난다() {
        given(smsMessageRepository.findById(99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> smsService.resendMessage(99L))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(SmsErrorCode.MESSAGE_NOT_FOUND));
    }

    @Test
    void 주문단위_재발송은_같은_수신번호와_이미지의_실패행이_여러개여도_한번만_발송한다() {
        List<SmsMessage> rows = List.of(
                failedDelivery(1L, "img1"), failedDelivery(2L, "img1"),
                failedDelivery(3L, "img1"), failedDelivery(4L, "img1"));
        given(smsMessageRepository.findAllByOrderId(1L)).willReturn(rows);
        stubSendPath();
        given(smsClient.send(any(), any(), any(), any(), any(), any(), any()))
                .willReturn(new SmsResult(true, "msg-1", null));

        smsService.resend(1L);

        verify(smsClient, times(1)).send(any(), any(), any(), any(), any(), any(), any());
        ArgumentCaptor<SmsMessage> captor = ArgumentCaptor.forClass(SmsMessage.class);
        verify(smsMessageRepository, times(1)).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(1L);
        assertThat(captor.getValue().getStatus()).isEqualTo(SmsStatus.SUCCESS);
    }

    @Test
    void 주문단위_재발송은_이미_성공한_같은_수신번호와_이미지가_있으면_발송하지_않는다() {
        List<SmsMessage> rows = List.of(
                failedDelivery(1L, "img1"),
                row(2L, SmsStatus.SUCCESS, "img1", SmsMessageType.DELIVERY, MessageChannel.SMS));
        given(smsMessageRepository.findAllByOrderId(1L)).willReturn(rows);

        smsService.resend(1L);

        verify(smsClientFactory, never()).getByProvider(any());
        verify(smsMessageRepository, never()).save(any());
    }

    @Test
    void 주문단위_재발송은_이미지가_다르면_각각_한번씩_발송한다() {
        List<SmsMessage> rows = List.of(
                failedDelivery(1L, "img1"), failedDelivery(2L, "img1"),
                failedDelivery(3L, "img2"));
        given(smsMessageRepository.findAllByOrderId(1L)).willReturn(rows);
        stubSendPath();
        given(smsClient.send(any(), any(), any(), any(), any(), any(), any()))
                .willReturn(new SmsResult(true, "msg-1", null));

        smsService.resend(1L);

        verify(smsClient, times(1)).send(eq(RECEIVER), any(), eq("img1"), any(), any(), any(), any());
        verify(smsClient, times(1)).send(eq(RECEIVER), any(), eq("img2"), any(), any(), any(), any());
        verify(smsMessageRepository, times(2)).save(any());
    }

    @Test
    void 주문단위_재발송은_수주사_알림과_알림톡_실패행을_재발송하지_않는다() {
        List<SmsMessage> rows = List.of(
                row(1L, SmsStatus.FAIL, null, SmsMessageType.ORDER_NOTIFY, MessageChannel.SMS),
                row(2L, SmsStatus.FAIL, null, SmsMessageType.DELIVERY, MessageChannel.ALIMTALK));
        given(smsMessageRepository.findAllByOrderId(1L)).willReturn(rows);

        smsService.resend(1L);

        verify(smsClientFactory, never()).getByProvider(any());
        verify(smsMessageRepository, never()).save(any());
    }
}
