package com.greenlink.shopcore.application.phoneverification.service;

import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import com.greenlink.shopcore.application.phoneverification.dto.PhoneVerificationConfirmed;
import com.greenlink.shopcore.application.phoneverification.port.VerificationSmsSender;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.phoneverification.model.PhoneVerification;
import com.greenlink.shopcore.domain.phoneverification.port.PhoneVerificationRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PhoneVerificationServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 10, 0);
    private static final String PHONE = "01012345678";

    @Mock ShopBrandRepository brandRepository;
    @Mock PhoneVerificationRepository verificationRepository;
    @Mock VerificationSmsSender smsSender;
    @Mock SignupRateLimiter rateLimiter;

    PhoneVerificationService service;

    @BeforeEach
    void setUp() {
        service = new PhoneVerificationService(brandRepository, verificationRepository, smsSender, rateLimiter,
            Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
        given(brandRepository.findBySlug("ai-flower")).willReturn(Optional.of(ShopBrand.of(1L, 7L, "AI flower", "ai-flower", null)));
        given(rateLimiter.tryAcquire(any(), any())).willReturn(true);
        given(verificationRepository.findLatest(1L, PHONE)).willReturn(Optional.empty());
        given(verificationRepository.save(any())).willAnswer(inv -> {
            PhoneVerification v = inv.getArgument(0);
            return PhoneVerification.restore(v.getId() == null ? 10L : v.getId(), v.getBrandId(), v.getPhone(), v.getCodeSalt(),
                v.getCodeHash(), v.getExpiresAt(), v.getAttempts(), v.getVerifiedAt(), v.getTokenHash(),
                v.getTokenExpiresAt(), v.getConsumedAt(), v.getCreatedAt());
        });
    }

    @Test
    void 발송하면_해시만_저장하고_브랜드_이름으로_6자리_번호를_보낸다() {
        service.send("ai-flower", "010-1234-5678", "1.1.1.1");

        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(smsSender).send(eq("AI flower"), eq(PHONE), code.capture());
        assertThat(code.getValue()).matches("\\d{6}");
        ArgumentCaptor<PhoneVerification> saved = ArgumentCaptor.forClass(PhoneVerification.class);
        verify(verificationRepository).save(saved.capture());
        assertThat(saved.getValue().getPhone()).isEqualTo(PHONE);
        assertThat(saved.getValue().getCodeHash()).isNotEqualTo(code.getValue());
        // 발송된 번호로 확인되는지
        assertThat(saved.getValue().confirm(code.getValue(), "t", NOW)).isEqualTo(PhoneVerification.ConfirmResult.CONFIRMED);
    }

    @Test
    void 일분_안에_다시_받으면_거부한다() {
        given(verificationRepository.findLatest(1L, PHONE))
            .willReturn(Optional.of(PhoneVerification.issue(1L, PHONE, "111111", "s", NOW.minusSeconds(30))));

        assertThatThrownBy(() -> service.send("ai-flower", PHONE, "1.1.1.1"))
            .isInstanceOf(ShopBusinessException.class)
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFY_TOO_SOON);
        verify(smsSender, never()).send(any(), any(), any());
    }

    @Test
    void 일분이_지나면_다시_받을_수_있다() {
        given(verificationRepository.findLatest(1L, PHONE))
            .willReturn(Optional.of(PhoneVerification.issue(1L, PHONE, "111111", "s", NOW.minusSeconds(61))));

        service.send("ai-flower", PHONE, "1.1.1.1");

        verify(smsSender).send(eq("AI flower"), eq(PHONE), anyString());
    }

    @Test
    void 하루_10회를_넘으면_거부한다() {
        given(verificationRepository.countIssuedSince(1L, PHONE, NOW.minusDays(1))).willReturn(10L);

        assertThatThrownBy(() -> service.send("ai-flower", PHONE, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFY_DAILY_LIMIT);
        verify(smsSender, never()).send(any(), any(), any());
    }

    @Test
    void IP_한도를_넘으면_거부한다() {
        given(rateLimiter.tryAcquire(Bucket.PHONE_VERIFY_SEND, "1.1.1.1")).willReturn(false);

        assertThatThrownBy(() -> service.send("ai-flower", PHONE, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFY_RATE_LIMITED);
        verify(verificationRepository, never()).save(any());
    }

    @Test
    void 잘못된_번호는_거부한다() {
        assertThatThrownBy(() -> service.send("ai-flower", "02-123-4567", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_INVALID);
        verify(smsSender, never()).send(any(), any(), any());
    }

    @Test
    void 발송에_실패하면_그_건을_지우고_오류를_낸다() {
        doThrow(new IllegalStateException("502")).when(smsSender).send(any(), any(), any());

        assertThatThrownBy(() -> service.send("ai-flower", PHONE, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFY_SEND_FAILED);
        verify(verificationRepository).delete(10L);
    }

    @Test
    void 브랜드_이름은_대괄호를_빼고_20자로_자른다() {
        assertThat(PhoneVerificationService.senderName(ShopBrand.of(1L, 7L, "[꽃]집", "x", null))).isEqualTo("꽃집");
        assertThat(PhoneVerificationService.senderName(ShopBrand.of(1L, 7L, "가".repeat(25), "x", null))).hasSize(20);
    }

    @Test
    void 맞는_번호면_토큰을_주고_저장한다() {
        PhoneVerification v = PhoneVerification.issue(1L, PHONE, "123456", "s", NOW.minusMinutes(1));
        given(verificationRepository.findLatest(1L, PHONE)).willReturn(Optional.of(v));

        PhoneVerificationConfirmed confirmed = service.confirm("ai-flower", "010-1234-5678", " 123456 ", "1.1.1.1");

        assertThat(confirmed.verificationToken()).hasSizeGreaterThanOrEqualTo(40);
        assertThat(confirmed.expiresInSeconds()).isEqualTo(600);
        assertThat(v.getTokenHash()).isEqualTo(PhoneVerification.sha256(confirmed.verificationToken()));
        verify(verificationRepository).save(v);
    }

    @Test
    void 틀리면_시도_횟수를_저장하고_오류를_낸다() {
        PhoneVerification v = PhoneVerification.issue(1L, PHONE, "123456", "s", NOW);
        given(verificationRepository.findLatest(1L, PHONE)).willReturn(Optional.of(v));

        assertThatThrownBy(() -> service.confirm("ai-flower", PHONE, "000000", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_CODE_INVALID);
        assertThat(v.getAttempts()).isEqualTo(1);
        verify(verificationRepository).save(v);
    }

    @Test
    void 만료면_만료_오류다() {
        given(verificationRepository.findLatest(1L, PHONE))
            .willReturn(Optional.of(PhoneVerification.issue(1L, PHONE, "123456", "s", NOW.minusMinutes(4))));

        assertThatThrownBy(() -> service.confirm("ai-flower", PHONE, "123456", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_CODE_EXPIRED);
    }

    @Test
    void 받은_적_없는_번호는_인증번호_오류다() {
        assertThatThrownBy(() -> service.confirm("ai-flower", PHONE, "123456", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_CODE_INVALID);
    }

    @Test
    void 토큰을_소진하면_다시_쓸_수_없다() {
        PhoneVerification v = PhoneVerification.issue(1L, PHONE, "123456", "s", NOW);
        v.confirm("123456", "tok", NOW);
        given(verificationRepository.findByTokenHash(PhoneVerification.sha256("tok"))).willReturn(Optional.of(v));

        service.consume(1L, PHONE, "tok");

        assertThat(v.getConsumedAt()).isEqualTo(NOW);
        verify(verificationRepository).save(v);
        assertThatThrownBy(() -> service.consume(1L, PHONE, "tok"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
    }

    @Test
    void 다른_번호나_없는_토큰은_소진할_수_없다() {
        PhoneVerification v = PhoneVerification.issue(1L, PHONE, "123456", "s", NOW);
        v.confirm("123456", "tok", NOW);
        given(verificationRepository.findByTokenHash(PhoneVerification.sha256("tok"))).willReturn(Optional.of(v));

        assertThatThrownBy(() -> service.consume(1L, "01099998888", "tok"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        assertThatThrownBy(() -> service.consume(1L, PHONE, ""))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        assertThatThrownBy(() -> service.consume(1L, PHONE, "unknown"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        assertThat(v.getConsumedAt()).isNull();
    }
}
