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
        assertThat(saved.getValue().matches(code.getValue())).isTrue();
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

    private PhoneVerification stored(int attempts, LocalDateTime createdAt) {
        PhoneVerification v = PhoneVerification.issue(1L, PHONE, "123456", "s", createdAt);
        return PhoneVerification.restore(5L, 1L, PHONE, v.getCodeSalt(), v.getCodeHash(), v.getExpiresAt(), attempts,
            null, null, null, null, createdAt);
    }

    private PhoneVerification verified(String token, LocalDateTime consumedAt) {
        PhoneVerification v = PhoneVerification.issue(1L, PHONE, "123456", "s", NOW);
        return PhoneVerification.restore(5L, 1L, PHONE, v.getCodeSalt(), v.getCodeHash(), v.getExpiresAt(), 1,
            NOW, PhoneVerification.sha256(token), NOW.plusMinutes(10), consumedAt, NOW);
    }

    @Test
    void 맞는_번호면_시도를_차지하고_토큰_해시를_조건부로_기록한다() {
        given(verificationRepository.findLatest(1L, PHONE)).willReturn(Optional.of(stored(0, NOW.minusMinutes(1))));
        given(verificationRepository.claimAttempt(5L, 5)).willReturn(true);
        given(verificationRepository.markVerified(eq(5L), anyString(), any(), any())).willReturn(true);

        PhoneVerificationConfirmed confirmed = service.confirm("ai-flower", "010-1234-5678", " 123456 ", "1.1.1.1");

        assertThat(confirmed.verificationToken()).hasSizeGreaterThanOrEqualTo(40);
        assertThat(confirmed.expiresInSeconds()).isEqualTo(600);
        verify(verificationRepository).markVerified(5L, PhoneVerification.sha256(confirmed.verificationToken()),
            NOW.plusMinutes(10), NOW);
    }

    @Test
    void 틀리면_시도만_차지하고_인증하지_않는다() {
        given(verificationRepository.findLatest(1L, PHONE)).willReturn(Optional.of(stored(0, NOW)));
        given(verificationRepository.claimAttempt(5L, 5)).willReturn(true);

        assertThatThrownBy(() -> service.confirm("ai-flower", PHONE, "000000", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_CODE_INVALID);
        verify(verificationRepository).claimAttempt(5L, 5);
        verify(verificationRepository, never()).markVerified(any(), any(), any(), any());
    }

    @Test
    void 다섯_번째로_틀리면_차단_오류다() {
        given(verificationRepository.findLatest(1L, PHONE)).willReturn(Optional.of(stored(4, NOW)));
        given(verificationRepository.claimAttempt(5L, 5)).willReturn(true);

        assertThatThrownBy(() -> service.confirm("ai-flower", PHONE, "000000", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_CODE_ATTEMPTS_EXCEEDED);
    }

    @Test
    void 동시_요청으로_시도를_차지하지_못하면_맞는_번호도_거부한다() {
        given(verificationRepository.findLatest(1L, PHONE)).willReturn(Optional.of(stored(4, NOW)));
        given(verificationRepository.claimAttempt(5L, 5)).willReturn(false);

        assertThatThrownBy(() -> service.confirm("ai-flower", PHONE, "123456", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_CODE_ATTEMPTS_EXCEEDED);
        verify(verificationRepository, never()).markVerified(any(), any(), any(), any());
    }

    @Test
    void 동시에_먼저_인증된_건이면_토큰을_주지_않는다() {
        given(verificationRepository.findLatest(1L, PHONE)).willReturn(Optional.of(stored(0, NOW)));
        given(verificationRepository.claimAttempt(5L, 5)).willReturn(true);
        given(verificationRepository.markVerified(eq(5L), anyString(), any(), any())).willReturn(false);

        assertThatThrownBy(() -> service.confirm("ai-flower", PHONE, "123456", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
    }

    @Test
    void 만료면_시도를_차지하지_않고_만료_오류다() {
        given(verificationRepository.findLatest(1L, PHONE)).willReturn(Optional.of(stored(0, NOW.minusMinutes(4))));

        assertThatThrownBy(() -> service.confirm("ai-flower", PHONE, "123456", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_CODE_EXPIRED);
        verify(verificationRepository, never()).claimAttempt(any(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void 받은_적_없는_번호는_인증번호_오류다() {
        assertThatThrownBy(() -> service.confirm("ai-flower", PHONE, "123456", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_CODE_INVALID);
    }

    @Test
    void 토큰은_조건부_소진에_성공해야_통과한다() {
        given(verificationRepository.findByTokenHash(PhoneVerification.sha256("tok"))).willReturn(Optional.of(verified("tok", null)));
        given(verificationRepository.markConsumed(5L, NOW)).willReturn(true, false);

        service.consume(1L, PHONE, "tok");
        // 같은 토큰 동시 요청: 두 번째는 조건부 갱신이 0건
        assertThatThrownBy(() -> service.consume(1L, PHONE, "tok"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
    }

    @Test
    void 이미_소진했거나_다른_번호_없는_토큰은_거부한다() {
        given(verificationRepository.findByTokenHash(PhoneVerification.sha256("used"))).willReturn(Optional.of(verified("used", NOW)));
        given(verificationRepository.findByTokenHash(PhoneVerification.sha256("tok"))).willReturn(Optional.of(verified("tok", null)));

        assertThatThrownBy(() -> service.consume(1L, PHONE, "used"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        assertThatThrownBy(() -> service.consume(1L, "01099998888", "tok"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        assertThatThrownBy(() -> service.consume(1L, PHONE, ""))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        assertThatThrownBy(() -> service.consume(1L, PHONE, "unknown"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        verify(verificationRepository, never()).markConsumed(any(), any());
    }

    @Test
    void 유효성_확인은_토큰을_소진하지_않는다() {
        given(verificationRepository.findByTokenHash(PhoneVerification.sha256("tok"))).willReturn(Optional.of(verified("tok", null)));
        given(verificationRepository.findByTokenHash(PhoneVerification.sha256("used"))).willReturn(Optional.of(verified("used", NOW)));

        service.requireValid(1L, PHONE, "tok");
        assertThatThrownBy(() -> service.requireValid(1L, PHONE, "used"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        assertThatThrownBy(() -> service.requireValid(1L, "01099998888", "tok"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        verify(verificationRepository, never()).markConsumed(any(), any());
    }
}
