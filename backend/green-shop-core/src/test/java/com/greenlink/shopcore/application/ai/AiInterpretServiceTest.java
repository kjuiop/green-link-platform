package com.greenlink.shopcore.application.ai;

import com.greenlink.shopcore.application.ai.dto.AiCredentials;
import com.greenlink.shopcore.application.ai.dto.InterpretCommand;
import com.greenlink.shopcore.application.ai.dto.InterpretKind;
import com.greenlink.shopcore.application.ai.dto.InterpretResult;
import com.greenlink.shopcore.application.ai.dto.PreferenceInterpretation;
import com.greenlink.shopcore.application.ai.dto.ScheduleInterpretation;
import com.greenlink.shopcore.application.ai.port.AiTextInterpreter;
import com.greenlink.shopcore.application.ai.port.AiUsageLimiter;
import com.greenlink.shopcore.application.ai.port.SecretCipher;
import com.greenlink.shopcore.application.ai.service.AiCredentialProvider;
import com.greenlink.shopcore.application.ai.service.AiInterpretService;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import com.greenlink.shopcore.domain.ai.model.AiProvider;
import com.greenlink.shopcore.domain.ai.model.CompanyAiSetting;
import com.greenlink.shopcore.domain.ai.port.CompanyAiSettingRepository;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** 가상 데이터만 사용한다. */
@ExtendWith(MockitoExtension.class)
class AiInterpretServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 4, 10, 0);
    private static final String SLUG = "ai-flower";
    private static final String IP = "1.1.1.1";
    private static final String USER = "session:11111111-2222-3333-4444-555555555555";

    @Mock ShopBrandRepository brandRepository;
    @Mock CompanyAiSettingRepository settingRepository;
    @Mock SecretCipher cipher;
    @Mock AiTextInterpreter interpreter;
    @Mock SignupRateLimiter rateLimiter;
    @Mock AiUsageLimiter usageLimiter;

    private AiInterpretService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        service = new AiInterpretService(brandRepository,
            new AiCredentialProvider(settingRepository, cipher, "claude-haiku-5-5"), interpreter, rateLimiter, usageLimiter,
            clock);
    }

    private void givenReady() {
        given(rateLimiter.tryAcquire(Bucket.AI_INTERPRET, IP)).willReturn(true);
        given(brandRepository.findBySlug(SLUG)).willReturn(Optional.of(ShopBrand.of(1L, 7L, "AI flower", SLUG, null)));
        given(settingRepository.findByCompanyId(7L)).willReturn(Optional.of(
            CompanyAiSetting.of(1L, 0L, 7L, AiProvider.ANTHROPIC, "v1:cipher", "abcd", null, true, 1L, NOW)));
        given(cipher.decrypt("v1:cipher")).willReturn("sk-ant-plain-key-123456");
        given(usageLimiter.tryConsume(USER)).willReturn(true);
    }

    private void givenSchedule(String at, String evidence) {
        given(interpreter.schedule(any(AiCredentials.class), anyString(), anyString(), anyList(), any(LocalDate.class)))
            .willReturn(new ScheduleInterpretation(at, evidence));
    }

    private static InterpretCommand schedule(String text) {
        return new InterpretCommand(InterpretKind.SCHEDULE, text, "FUNERAL", List.of());
    }

    private static InterpretCommand preference(String text) {
        return new InterpretCommand(InterpretKind.PREFERENCE, text, null, null);
    }

    private static void assertCode(Throwable t, ShopErrorCode code) {
        assertThat(t).isInstanceOfSatisfying(ShopBusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    void 일시를_읽으면_understood이고_근거는_원문에_있을_때만_남긴다() {
        givenReady();
        givenSchedule("2026-12-06T10:00", "모레 오전 열 시");

        InterpretResult r = service.interpret(SLUG, schedule("모레 오전 열 시까지 부탁해요"), IP, USER);

        assertThat(r.kind()).isEqualTo(InterpretKind.SCHEDULE);
        assertThat(r.understood()).isTrue();
        assertThat(r.scheduledAt()).isEqualTo("2026-12-06T10:00");
        assertThat(r.evidence()).isEqualTo("모레 오전 열 시");
    }

    @Test
    void 원문에_없는_근거는_버린다() {
        givenReady();
        givenSchedule("2026-12-06T10:00", "원문에 없는 말");

        assertThat(service.interpret(SLUG, schedule("모레 오전 열 시"), IP, USER).evidence()).isEmpty();
    }

    @Test
    void 형식이_틀리거나_범위_밖인_일시는_버리고_되묻게_한다() {
        givenReady();
        given(interpreter.schedule(any(AiCredentials.class), anyString(), anyString(), anyList(), any(LocalDate.class)))
            .willReturn(new ScheduleInterpretation("모레 10시", "모레"),
                new ScheduleInterpretation("2026-12-01T10:00", "모레"),
                new ScheduleInterpretation("2028-01-01T10:00", "모레"),
                new ScheduleInterpretation("", ""));

        for (int i = 0; i < 4; i++) {
            InterpretResult r = service.interpret(SLUG, schedule("모레 아침 일찍"), IP, USER);
            assertThat(r.understood()).isFalse();
            assertThat(r.scheduledAt()).isEmpty();
            assertThat(r.evidence()).isEmpty();
        }
    }

    @Test
    void 일시_맥락은_행사종류를_정리하고_알려진_일정은_4개_100자로_자른다() {
        givenReady();
        givenSchedule("", "");
        List<String> known = Arrays.asList("입관: 2026-12-05T14:00", null, "발인: 2026-12-06T07:00", "가".repeat(150),
            "a", "b");

        service.interpret(SLUG, new InterpretCommand(InterpretKind.SCHEDULE, "발인 전에요", "funeral", known), IP, USER);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(interpreter).schedule(any(AiCredentials.class), eq("발인 전에요"), eq("FUNERAL"), captor.capture(),
            eq(NOW.toLocalDate()));
        assertThat(captor.getValue()).hasSize(4);
        assertThat(captor.getValue().get(2)).hasSize(100);
    }

    @Test
    void 선호는_정해진_값만_남기고_중복과_4개_이상은_정리한다() {
        givenReady();
        given(interpreter.preference(any(AiCredentials.class), anyString())).willReturn(new PreferenceInterpretation(
            List.of("price", "PRICE", "ON_TIME", "BOGUS", "ACCURACY", "URGENT"), 50_000L, "rice_wreath", true, null, "TOP"));

        InterpretResult r = service.interpret(SLUG, preference("싸고 제시간에 오는 쌀화환, 5만원 안쪽"), IP, USER);

        assertThat(r.understood()).isTrue();
        assertThat(r.priorities()).containsExactly("PRICE", "ON_TIME", "ACCURACY");
        assertThat(r.budget()).isEqualTo(50_000L);
        assertThat(r.category()).isEqualTo("RICE_WREATH");
        assertThat(r.next()).isTrue();
        assertThat(r.reset()).isFalse();
        assertThat(r.choose()).isEqualTo("TOP");
    }

    @Test
    void 예산은_1만원부터_1천만원까지만_받고_정해지지_않은_값은_버린다() {
        givenReady();
        given(interpreter.preference(any(AiCredentials.class), anyString())).willReturn(
            new PreferenceInterpretation(List.of(), 10_000L, null, null, null, null),
            new PreferenceInterpretation(List.of(), 5L, "SOMETHING", null, null, "BEST"),
            new PreferenceInterpretation(null, 20_000_000L, null, null, null, null));

        assertThat(service.interpret(SLUG, preference("만원 이하"), IP, USER).budget()).isEqualTo(10_000L);

        InterpretResult misread = service.interpret(SLUG, preference("5만"), IP, USER);
        assertThat(misread.budget()).isNull();
        assertThat(misread.category()).isNull();
        assertThat(misread.choose()).isNull();
        assertThat(misread.understood()).isFalse();

        assertThat(service.interpret(SLUG, preference("2천만원"), IP, USER).understood()).isFalse();
    }

    @Test
    void 키가_없으면_AI를_부르지_않고_AI_NOT_CONFIGURED() {
        given(rateLimiter.tryAcquire(Bucket.AI_INTERPRET, IP)).willReturn(true);
        given(brandRepository.findBySlug(SLUG)).willReturn(Optional.of(ShopBrand.of(1L, 7L, "AI flower", SLUG, null)));
        given(settingRepository.findByCompanyId(7L)).willReturn(Optional.empty());

        assertCode(catchThrowable(() -> service.interpret(SLUG, schedule("모레 10시"), IP, USER)), ShopErrorCode.AI_NOT_CONFIGURED);
        verifyNoInteractions(interpreter, cipher);
    }

    @Test
    void 한도를_넘으면_아무것도_조회하지_않고_AI_RATE_LIMITED() {
        given(rateLimiter.tryAcquire(Bucket.AI_INTERPRET, IP)).willReturn(false);

        assertCode(catchThrowable(() -> service.interpret(SLUG, schedule("모레 10시"), IP, USER)), ShopErrorCode.AI_RATE_LIMITED);
        verifyNoInteractions(brandRepository, settingRepository, interpreter);
    }

    @Test
    void 빈_문장_301자_종류_없음은_AI_INPUT_INVALID() {
        given(rateLimiter.tryAcquire(Bucket.AI_INTERPRET, IP)).willReturn(true);

        assertCode(catchThrowable(() -> service.interpret(SLUG, schedule("  <message> </message> "), IP, USER)),
            ShopErrorCode.AI_INPUT_INVALID);
        assertCode(catchThrowable(() -> service.interpret(SLUG, schedule("가".repeat(301)), IP, USER)),
            ShopErrorCode.AI_INPUT_INVALID);
        assertCode(catchThrowable(() -> service.interpret(SLUG, new InterpretCommand(null, "모레", null, null), IP, USER)),
            ShopErrorCode.AI_INPUT_INVALID);
        verifyNoInteractions(brandRepository, interpreter);
    }

    @Test
    void AI_장애는_그대로_AI_UNAVAILABLE() {
        givenReady();
        given(interpreter.preference(any(AiCredentials.class), anyString()))
            .willThrow(new ShopBusinessException(ShopErrorCode.AI_UNAVAILABLE));

        assertCode(catchThrowable(() -> service.interpret(SLUG, preference("다른 데요"), IP, USER)), ShopErrorCode.AI_UNAVAILABLE);
    }

    @Test
    void AI를_부를_때_사용자_한도를_1회_소모한다() {
        givenReady();
        givenSchedule("2026-12-06T10:00", "모레 오전 열 시");

        service.interpret(SLUG, schedule("모레 오전 열 시"), IP, USER);

        verify(usageLimiter).tryConsume(USER);
    }

    @Test
    void 사용자_한도를_넘으면_AI를_부르지_않고_AI_RATE_LIMITED() {
        given(rateLimiter.tryAcquire(Bucket.AI_INTERPRET, IP)).willReturn(true);
        given(brandRepository.findBySlug(SLUG)).willReturn(Optional.of(ShopBrand.of(1L, 7L, "AI flower", SLUG, null)));
        given(settingRepository.findByCompanyId(7L)).willReturn(Optional.of(
            CompanyAiSetting.of(1L, 0L, 7L, AiProvider.ANTHROPIC, "v1:cipher", "abcd", null, true, 1L, NOW)));
        given(usageLimiter.tryConsume(USER)).willReturn(false);

        assertCode(catchThrowable(() -> service.interpret(SLUG, schedule("모레 10시"), IP, USER)),
            ShopErrorCode.AI_RATE_LIMITED);
        verifyNoInteractions(interpreter, cipher);
    }

    @Test
    void 키가_없거나_입력이_잘못되면_사용자_한도를_쓰지_않는다() {
        given(rateLimiter.tryAcquire(Bucket.AI_INTERPRET, IP)).willReturn(true);
        given(brandRepository.findBySlug(SLUG)).willReturn(Optional.of(ShopBrand.of(1L, 7L, "AI flower", SLUG, null)));
        given(settingRepository.findByCompanyId(7L)).willReturn(Optional.empty());

        catchThrowable(() -> service.interpret(SLUG, schedule("모레 10시"), IP, USER));
        catchThrowable(() -> service.interpret(SLUG, schedule(" "), IP, USER));

        verifyNoInteractions(usageLimiter);
    }
}
