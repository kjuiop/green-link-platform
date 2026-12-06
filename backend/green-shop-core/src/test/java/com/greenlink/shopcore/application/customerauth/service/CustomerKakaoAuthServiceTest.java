package com.greenlink.shopcore.application.customerauth.service;

import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.customerauth.dto.CustomerSession;
import com.greenlink.shopcore.application.customerauth.dto.KakaoLoginResult;
import com.greenlink.shopcore.application.customerauth.dto.KakaoUser;
import com.greenlink.shopcore.application.customerauth.port.KakaoSignupTicketCodec;
import com.greenlink.shopcore.application.customerauth.port.KakaoSignupTicketCodec.KakaoSignupTicket;
import com.greenlink.shopcore.application.phoneverification.usecase.PhoneVerificationUseCase;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.application.customerauth.port.CustomerTokenIssuer;
import com.greenlink.shopcore.application.customerauth.port.KakaoOAuthClient;
import com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingQuery;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.customer.model.MemberAccount;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerType;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;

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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CustomerKakaoAuthServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 10, 0);
    private static final String REDIRECT = "https://dev-ai-flower.onurim.com/auth/kakao/callback";

    @Mock ShopBrandRepository brandRepository;
    @Mock SiteSettingQuery siteSettings;
    @Mock KakaoOAuthClient kakao;
    @Mock KakaoMemberRegistrar registrar;
    @Mock CustomerTokenIssuer tokenIssuer;
    @Mock SignupRateLimiter rateLimiter;
    @Mock KakaoSignupTicketCodec ticketCodec;
    @Mock PhoneVerificationUseCase phoneVerification;

    CustomerKakaoAuthService service;

    @BeforeEach
    void setUp() {
        service = new CustomerKakaoAuthService(brandRepository, siteSettings, kakao, registrar, tokenIssuer, rateLimiter,
            ticketCodec, phoneVerification,
            Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE), "v1", "v1");
        given(brandRepository.findBySlug("ai-flower")).willReturn(Optional.of(ShopBrand.of(1L, 7L, "AI flower", "ai-flower", null)));
        given(rateLimiter.tryAcquire(any(), any())).willReturn(true);
        given(siteSettings.value(SiteSettingKey.KAKAO_REST_API_KEY)).willReturn(Optional.of("rest-key"));
        given(siteSettings.value(SiteSettingKey.KAKAO_CLIENT_SECRET)).willReturn(Optional.of("secret"));
        given(kakao.exchangeToken("rest-key", "secret", REDIRECT, "code")).willReturn("kakao-access");
        given(tokenIssuer.issueCustomer(any(), eq(1L))).willReturn("member-token");
        given(registrar.register(any(), anyString(), anyString(), any(), any())).willAnswer(inv -> member(inv.getArgument(3)));
    }

    private static ShopCustomer member(MemberAccount account) {
        return ShopCustomer.restore(30L, 1L, 7L, "01012345678", "김민수", ShopCustomerType.MEMBER, null, null, null, null,
            NOW, null).withAccount(account);
    }

    private void kakaoUser(KakaoUser user) {
        given(kakao.fetchUser("kakao-access")).willReturn(user);
    }

    @Test
    void 인가_주소는_사이트_설정의_REST_키로_만든다() {
        given(kakao.authorizeUrl("rest-key", REDIRECT, "st")).willReturn("https://kauth.kakao.com/oauth/authorize?x");

        assertThat(service.authorizeUrl("ai-flower", REDIRECT, "st")).startsWith("https://kauth.kakao.com");
    }

    @Test
    void REST_키가_없으면_카카오_로그인을_쓸_수_없다() {
        given(siteSettings.value(SiteSettingKey.KAKAO_REST_API_KEY)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.authorizeUrl("ai-flower", REDIRECT, "st"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.KAKAO_LOGIN_UNAVAILABLE);
        assertThatThrownBy(() -> service.login("ai-flower", "code", REDIRECT, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.KAKAO_LOGIN_UNAVAILABLE);
    }

    @Test
    void 로그인하면_카카오_값을_변환해_회원을_찾고_토큰을_준다() {
        kakaoUser(new KakaoUser("12345", " 김민수 ", "+82 10-1234-5678", "male", "30~39", "0101", "1990"));

        KakaoLoginResult session = service.login("ai-flower", "code", REDIRECT, "1.1.1.1");

        assertThat(session.accessToken()).isEqualTo("member-token");
        assertThat(session.phoneRequired()).isFalse();
        ArgumentCaptor<MemberAccount> account = ArgumentCaptor.forClass(MemberAccount.class);
        verify(registrar).register(any(), eq("01012345678"), eq("김민수"), account.capture(), eq(NOW));
        assertThat(account.getValue().getKakaoId()).isEqualTo("12345");
        assertThat(account.getValue().getProfile().ageRange()).isEqualTo("30대");
        assertThat(account.getValue().getConsent().termsVersion()).isEqualTo("v1");
        assertThat(account.getValue().getConsent().agreedAt()).isEqualTo(NOW);
        assertThat(account.getValue().getConsent().optionalAgreedAt()).isEqualTo(NOW);
        assertThat(account.getValue().getConsent().marketingAgreed()).isFalse();
    }

    @Test
    void 선택_정보를_동의하지_않았으면_선택_동의_시각이_없다() {
        kakaoUser(new KakaoUser("12345", "김민수", "+82 10-1234-5678", null, null, null, null));

        service.login("ai-flower", "code", REDIRECT, "1.1.1.1");

        ArgumentCaptor<MemberAccount> account = ArgumentCaptor.forClass(MemberAccount.class);
        verify(registrar).register(any(), any(), any(), account.capture(), any());
        assertThat(account.getValue().getConsent().optionalAgreedAt()).isNull();
    }

    @Test
    void 신규인데_휴대폰이_없으면_회원을_만들지_않고_가입_대기표를_준다() {
        KakaoUser user = new KakaoUser("12345", "김민수", null, null, null, null, null);
        kakaoUser(user);
        given(ticketCodec.issueTicket(1L, user)).willReturn("ticket");

        KakaoLoginResult result = service.login("ai-flower", "code", REDIRECT, "1.1.1.1");

        assertThat(result.signupRequired()).isTrue();
        assertThat(result.phoneRequired()).isTrue();
        assertThat(result.nameRequired()).isFalse();
        assertThat(result.signupTicket()).isEqualTo("ticket");
        assertThat(result.accessToken()).isNull();
        verify(registrar, never()).register(any(), any(), any(), any(), any());
    }

    @Test
    void 이미_이_카카오로_가입한_회원은_휴대폰이_없어도_로그인된다() {
        kakaoUser(new KakaoUser("12345", "김민수", null, null, null, null, null));
        given(registrar.findLinked(any(), eq("12345"))).willReturn(Optional.of(member(null)));

        KakaoLoginResult result = service.login("ai-flower", "code", REDIRECT, "1.1.1.1");

        assertThat(result.phoneRequired()).isFalse();
        assertThat(result.accessToken()).isEqualTo("member-token");
        verify(ticketCodec, never()).issueTicket(any(), any());
        verify(registrar, never()).register(any(), any(), any(), any(), any());
    }

    @Test
    void 신규인데_이름이_없으면_이름만_받도록_가입_대기표를_준다() {
        KakaoUser user = new KakaoUser("12345", "  ", "+82 10-1234-5678", null, null, null, null);
        kakaoUser(user);
        given(ticketCodec.issueTicket(1L, user)).willReturn("ticket");

        KakaoLoginResult result = service.login("ai-flower", "code", REDIRECT, "1.1.1.1");

        assertThat(result.signupRequired()).isTrue();
        assertThat(result.nameRequired()).isTrue();
        assertThat(result.phoneRequired()).isFalse();
        verify(registrar, never()).register(any(), any(), any(), any(), any());
    }

    @Test
    void 이름만_없던_가입은_문자_인증_없이_카카오_번호와_입력한_이름으로_가입한다() {
        given(ticketCodec.parseTicket("ticket")).willReturn(Optional.of(new KakaoSignupTicket(1L,
            new KakaoUser("12345", null, "+82 10-1234-5678", null, null, null, null))));

        service.completeSignup("ai-flower", "ticket", " 김민수 ", null, null, "1.1.1.1");

        verify(registrar).register(any(), eq("01012345678"), eq("김민수"), any(), eq(NOW));
        verify(phoneVerification, never()).requireValid(any(), any(), any());
        verify(phoneVerification, never()).consume(any(), any(), any());
    }

    @Test
    void 이름과_번호가_모두_없던_가입은_둘_다_받는다() {
        given(ticketCodec.parseTicket("ticket")).willReturn(Optional.of(new KakaoSignupTicket(1L,
            new KakaoUser("12345", null, null, null, null, null, null))));

        service.completeSignup("ai-flower", "ticket", "김민수", "010-1234-5678", "vt", "1.1.1.1");

        verify(phoneVerification).consume(1L, "01012345678", "vt");
        verify(registrar).register(any(), eq("01012345678"), eq("김민수"), any(), eq(NOW));
    }

    @Test
    void 이름이_없던_가입에_이름을_비우거나_너무_길면_거부한다() {
        given(ticketCodec.parseTicket("ticket")).willReturn(Optional.of(new KakaoSignupTicket(1L,
            new KakaoUser("12345", null, null, null, null, null, null))));

        assertThatThrownBy(() -> service.completeSignup("ai-flower", "ticket", " ", "01012345678", "vt", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_NAME_INVALID);
        assertThatThrownBy(() -> service.completeSignup("ai-flower", "ticket", "가".repeat(51), "01012345678", "vt", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_NAME_INVALID);
        verify(phoneVerification, never()).requireValid(any(), any(), any());
        verify(registrar, never()).register(any(), any(), any(), any(), any());
    }

    @Test
    void 카카오가_이름을_줬으면_입력한_이름은_쓰지_않는다() {
        ticket(1L);

        service.completeSignup("ai-flower", "ticket", "다른이름", "01012345678", "vt", "1.1.1.1");

        verify(registrar).register(any(), eq("01012345678"), eq("김민수"), any(), eq(NOW));
    }

    private void ticket(Long brandId) {
        given(ticketCodec.parseTicket("ticket")).willReturn(Optional.of(new KakaoSignupTicket(brandId,
            new KakaoUser("12345", "김민수", null, "female", "30~39", null, null))));
    }

    @Test
    void 가입_마치기는_문자_인증을_확인하고_소진한_뒤_대기표의_카카오_값으로_가입한다() {
        ticket(1L);

        CustomerSession session = service.completeSignup("ai-flower", "ticket", null, "010-1234-5678", "vt", "1.1.1.1");

        assertThat(session.accessToken()).isEqualTo("member-token");
        verify(phoneVerification).requireValid(1L, "01012345678", "vt");
        verify(phoneVerification).consume(1L, "01012345678", "vt");
        ArgumentCaptor<MemberAccount> account = ArgumentCaptor.forClass(MemberAccount.class);
        verify(registrar).register(any(), eq("01012345678"), eq("김민수"), account.capture(), eq(NOW));
        assertThat(account.getValue().getKakaoId()).isEqualTo("12345");
        assertThat(account.getValue().getProfile().ageRange()).isEqualTo("30대");
    }

    @Test
    void 만료_위조_다른_브랜드_대기표는_거부한다() {
        given(ticketCodec.parseTicket("ticket")).willReturn(Optional.empty());
        assertThatThrownBy(() -> service.completeSignup("ai-flower", "ticket", null, "01012345678", "vt", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.KAKAO_SIGNUP_EXPIRED);

        ticket(2L);
        assertThatThrownBy(() -> service.completeSignup("ai-flower", "ticket", null, "01012345678", "vt", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.KAKAO_SIGNUP_EXPIRED);

        assertThatThrownBy(() -> service.completeSignup("ai-flower", " ", null, "01012345678", "vt", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.KAKAO_SIGNUP_EXPIRED);
        verify(registrar, never()).register(any(), any(), any(), any(), any());
    }

    @Test
    void 인증하지_않은_번호와_잘못된_번호는_가입하지_않는다() {
        ticket(1L);
        org.mockito.BDDMockito.willThrow(new ShopBusinessException(ShopErrorCode.PHONE_VERIFICATION_REQUIRED))
            .given(phoneVerification).requireValid(1L, "01012345678", "bad");

        assertThatThrownBy(() -> service.completeSignup("ai-flower", "ticket", null, "01012345678", "bad", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        assertThatThrownBy(() -> service.completeSignup("ai-flower", "ticket", null, "0212345678", "vt", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_PHONE_INVALID);
        verify(phoneVerification, never()).consume(any(), any(), any());
        verify(registrar, never()).register(any(), any(), any(), any(), any());
    }

    @Test
    void 대기표를_받은_사이에_같은_카카오로_가입됐으면_인증을_쓰지_않고_그_회원으로_로그인() {
        ticket(1L);
        given(registrar.findLinked(any(), eq("12345"))).willReturn(Optional.of(member(null)));

        assertThat(service.completeSignup("ai-flower", "ticket", null, "01012345678", "vt", "1.1.1.1").accessToken())
            .isEqualTo("member-token");
        verify(phoneVerification, never()).consume(any(), any(), any());
        verify(registrar, never()).register(any(), any(), any(), any(), any());
    }

    @Test
    void 가입_마치기도_한도를_넘으면_거부한다() {
        given(rateLimiter.tryAcquire(SignupRateLimiter.Bucket.CUSTOMER_LOGIN, "1.1.1.1")).willReturn(false);

        assertThatThrownBy(() -> service.completeSignup("ai-flower", "ticket", null, "01012345678", "vt", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_RATE_LIMITED);
        verify(ticketCodec, never()).parseTicket(any());
    }

    @Test
    void 카카오_호출이_실패하면_카카오_로그인_실패다() {
        given(kakao.exchangeToken(any(), any(), any(), any())).willThrow(new IllegalStateException("kakao token: HTTP 401"));

        assertThatThrownBy(() -> service.login("ai-flower", "code", REDIRECT, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.KAKAO_LOGIN_FAILED);
    }

    @Test
    void 동시_첫_로그인으로_충돌하면_한_번_더_찾는다() {
        kakaoUser(new KakaoUser("12345", "김민수", "+82 10-1234-5678", null, null, null, null));
        given(registrar.register(any(), anyString(), anyString(), any(), any()))
            .willThrow(new DataIntegrityViolationException("dup"))
            .willAnswer(inv -> member(inv.getArgument(3)));

        assertThat(service.login("ai-flower", "code", REDIRECT, "1.1.1.1").accessToken()).isEqualTo("member-token");
        verify(registrar, times(2)).register(any(), any(), any(), any(), any());
    }

    @Test
    void 로그인_한도를_넘으면_카카오를_부르지_않는다() {
        given(rateLimiter.tryAcquire(SignupRateLimiter.Bucket.CUSTOMER_LOGIN, "1.1.1.1")).willReturn(false);

        assertThatThrownBy(() -> service.login("ai-flower", "code", REDIRECT, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_RATE_LIMITED);
        verify(kakao, never()).exchangeToken(any(), any(), any(), any());
    }
}
