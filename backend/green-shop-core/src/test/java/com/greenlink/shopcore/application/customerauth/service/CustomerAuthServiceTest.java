package com.greenlink.shopcore.application.customerauth.service;

import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.customerauth.dto.CustomerSession;
import com.greenlink.shopcore.application.customerauth.dto.CustomerSignupCommand;
import com.greenlink.shopcore.application.customerauth.port.CustomerPasswordHasher;
import com.greenlink.shopcore.application.customerauth.port.CustomerTokenIssuer;
import com.greenlink.shopcore.application.phoneverification.usecase.PhoneVerificationUseCase;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.customer.model.MemberAccount;
import com.greenlink.shopcore.domain.customer.model.MemberConsent;
import com.greenlink.shopcore.domain.customer.model.MemberProfile;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerType;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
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
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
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
class CustomerAuthServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 10, 0);
    private static final String PHONE = "01012345678";
    private static final Clock CLOCK = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    /** 가입(NOW) 뒤에 발급된 토큰 */
    private static com.greenlink.shopcore.application.customerauth.dto.CustomerToken tok(Long customerId, Long brandId) {
        return new com.greenlink.shopcore.application.customerauth.dto.CustomerToken(customerId, brandId,
            NOW.plusMinutes(1).atZone(ZONE).toInstant());
    }

    @Mock ShopBrandRepository brandRepository;
    @Mock ShopCustomerRepository customerRepository;
    @Mock ShopOrderRepository orderRepository;
    @Mock PhoneVerificationUseCase phoneVerification;
    @Mock CustomerPasswordHasher passwordHasher;
    @Mock CustomerTokenIssuer tokenIssuer;
    @Mock SignupRateLimiter rateLimiter;

    CustomerAuthService service;

    @BeforeEach
    void setUp() {
        service = new CustomerAuthService(brandRepository, customerRepository, orderRepository, phoneVerification,
            passwordHasher, tokenIssuer, rateLimiter, new CustomerTokenResolver(brandRepository, customerRepository, CLOCK),
            CLOCK);
        given(brandRepository.findBySlug("ai-flower")).willReturn(Optional.of(ShopBrand.of(1L, 7L, "AI flower", "ai-flower", null)));
        given(rateLimiter.tryAcquire(any(), any())).willReturn(true);
        given(customerRepository.findByBrandIdAndPhone(1L, PHONE)).willReturn(Optional.empty());
        given(passwordHasher.hash("abcd1234")).willReturn("bcrypt-hash");
        given(tokenIssuer.issueCustomer(any(), eq(1L))).willReturn("member-token");
        given(customerRepository.saveMember(any())).willAnswer(inv -> {
            ShopCustomer c = inv.getArgument(0);
            return ShopCustomer.restore(c.getId() == null ? 30L : c.getId(), c.getBrandId(), c.getCompanyId(), c.getPhone(),
                c.getName(), c.getType(), c.getMemo(), null, null, null, c.getCreatedAt(), c.getLastOrderAt())
                .withAccount(c.getAccount());
        });
    }

    private static CustomerSignupCommand command(boolean optional, String birthyear) {
        return new CustomerSignupCommand(" Minsu01 ", "abcd1234", " 김민수 ", "010-1234-5678", "verify-token",
            true, true, true, optional, true, "v1", "v1", "MALE", "30대", "0229", birthyear);
    }

    private ShopCustomer member(String hash) {
        MemberAccount account = new MemberAccount("minsu01", hash, MemberProfile.EMPTY,
            new MemberConsent("v1", "v1", NOW, null, false, null), NOW, 0, null);
        return ShopCustomer.restore(30L, 1L, 7L, PHONE, "김민수", ShopCustomerType.MEMBER, null, null, null, null, NOW, null)
            .withAccount(account);
    }

    @Test
    void 같은_번호_고객이_없으면_새_회원을_만들고_토큰을_준다() {
        CustomerSession session = service.signup("ai-flower", command(true, "1990"), "1.1.1.1");

        assertThat(session.accessToken()).isEqualTo("member-token");
        assertThat(session.member().loginId()).isEqualTo("minsu01");
        ArgumentCaptor<ShopCustomer> saved = ArgumentCaptor.forClass(ShopCustomer.class);
        verify(customerRepository).saveMember(saved.capture());
        ShopCustomer c = saved.getValue();
        assertThat(c.getType()).isEqualTo(ShopCustomerType.MEMBER);
        assertThat(c.getName()).isEqualTo("김민수");
        assertThat(c.getPhone()).isEqualTo(PHONE);
        assertThat(c.getAccount().getPasswordHash()).isEqualTo("bcrypt-hash");
        assertThat(c.getAccount().getProfile()).isEqualTo(new MemberProfile("MALE", "30대", "0229", "1990"));
        assertThat(c.getAccount().getConsent().marketingAgreedAt()).isEqualTo(NOW);
        verify(phoneVerification).consume(1L, PHONE, "verify-token");
    }

    @Test
    void 같은_번호_비회원은_회원으로_전환한다() {
        ShopCustomer guest = ShopCustomer.restore(12L, 1L, 7L, PHONE, "주문자", ShopCustomerType.GUEST, "메모", null, null,
            null, NOW.minusDays(5), NOW.minusDays(1));
        given(customerRepository.findByBrandIdAndPhone(1L, PHONE)).willReturn(Optional.of(guest));

        service.signup("ai-flower", command(false, null), "1.1.1.1");

        verify(customerRepository).saveMember(guest);
        assertThat(guest.getType()).isEqualTo(ShopCustomerType.MEMBER);
        assertThat(guest.getId()).isEqualTo(12L);
        assertThat(guest.getAccount().getProfile()).isEqualTo(MemberProfile.EMPTY);
    }

    @Test
    void 이미_회원인_번호는_인증_토큰을_쓰기_전에_거부한다() {
        given(customerRepository.findByBrandIdAndPhone(1L, PHONE)).willReturn(Optional.of(member("h")));

        assertThatThrownBy(() -> service.signup("ai-flower", command(false, null), "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_ALREADY_MEMBER);
        verify(phoneVerification, never()).consume(any(), any(), any());
        verify(customerRepository, never()).saveMember(any());
    }

    @Test
    void 아이디가_겹치면_인증_토큰을_쓰기_전에_거부한다() {
        given(customerRepository.existsByBrandIdAndLoginId(1L, "minsu01")).willReturn(true);

        assertThatThrownBy(() -> service.signup("ai-flower", command(false, null), "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_LOGIN_ID_TAKEN);
        verify(phoneVerification, never()).consume(any(), any(), any());
    }

    @Test
    void 휴대폰_인증_토큰이_맞지_않으면_저장하지_않는다() {
        doThrow(new ShopBusinessException(ShopErrorCode.PHONE_VERIFICATION_REQUIRED))
            .when(phoneVerification).consume(1L, PHONE, "verify-token");

        assertThatThrownBy(() -> service.signup("ai-flower", command(false, null), "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        verify(customerRepository, never()).saveMember(any());
    }

    @Test
    void 동시_가입_유니크_충돌은_가입_충돌_오류다() {
        doThrow(new DataIntegrityViolationException("dup")).when(customerRepository).saveMember(any());

        assertThatThrownBy(() -> service.signup("ai-flower", command(false, null), "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_SIGNUP_CONFLICT);
    }

    @Test
    void 필수_동의나_형식이_틀리면_거부한다() {
        List<CustomerSignupCommand> bad = List.of(
            new CustomerSignupCommand("ab", "abcd1234", "김민수", PHONE, "t", true, true, true, false, false, "v1", "v1", null, null, null, null),
            new CustomerSignupCommand("minsu01", "abcdefgh", "김민수", PHONE, "t", true, true, true, false, false, "v1", "v1", null, null, null, null),
            new CustomerSignupCommand("minsu01", "abcd1234", " ", PHONE, "t", true, true, true, false, false, "v1", "v1", null, null, null, null),
            new CustomerSignupCommand("minsu01", "abcd1234", "김민수", "0212345678", "t", true, true, true, false, false, "v1", "v1", null, null, null, null),
            new CustomerSignupCommand("minsu01", "abcd1234", "김민수", PHONE, "t", false, true, true, false, false, "v1", "v1", null, null, null, null),
            new CustomerSignupCommand("minsu01", "abcd1234", "김민수", PHONE, "t", true, true, false, false, false, "v1", "v1", null, null, null, null),
            new CustomerSignupCommand("minsu01", "abcd1234", "김민수", PHONE, "t", true, true, true, false, false, "", "v1", null, null, null, null));
        for (CustomerSignupCommand cmd : bad) {
            assertThatThrownBy(() -> service.signup("ai-flower", cmd, "1.1.1.1"))
                .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_SIGNUP_INVALID);
        }
        verify(phoneVerification, never()).consume(any(), any(), any());
    }

    @Test
    void 선택_정보는_형식이_틀리면_거부하고_만_14세_미만_출생연도는_받지_않는다() {
        LocalDate today = NOW.toLocalDate();
        assertThat(CustomerAuthService.profileOf(command(true, "2012"), today).birthyear()).isEqualTo("2012");
        assertThatThrownBy(() -> CustomerAuthService.profileOf(command(true, "2013"), today))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_SIGNUP_INVALID);
        assertThatThrownBy(() -> CustomerAuthService.profileOf(
                new CustomerSignupCommand("a", "b", "c", "d", "e", true, true, true, true, false, "v1", "v1", "X", null, null, null), today))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_SIGNUP_INVALID);
        assertThatThrownBy(() -> CustomerAuthService.profileOf(
                new CustomerSignupCommand("a", "b", "c", "d", "e", true, true, true, true, false, "v1", "v1", null, null, "0431", null), today))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_SIGNUP_INVALID);
    }

    @Test
    void 선택_정보_동의가_없으면_선택_값이_틀려도_무시한다() {
        CustomerSignupCommand cmd = new CustomerSignupCommand("minsu01", "abcd1234", "김민수", PHONE, "t", true, true, true,
            false, false, "v1", "v1", "X", "?", "9999", "2025");

        service.signup("ai-flower", cmd, "1.1.1.1");

        ArgumentCaptor<ShopCustomer> saved = ArgumentCaptor.forClass(ShopCustomer.class);
        verify(customerRepository).saveMember(saved.capture());
        assertThat(saved.getValue().getAccount().getProfile()).isEqualTo(MemberProfile.EMPTY);
        assertThat(saved.getValue().getAccount().getConsent().optionalAgreedAt()).isNull();
    }

    @Test
    void 가입_한도를_넘으면_거부한다() {
        given(rateLimiter.tryAcquire(SignupRateLimiter.Bucket.CUSTOMER_SIGNUP, "1.1.1.1")).willReturn(false);

        assertThatThrownBy(() -> service.signup("ai-flower", command(false, null), "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_RATE_LIMITED);
    }

    @Test
    void 로그인은_아이디를_소문자로_찾고_비밀번호가_맞으면_토큰을_준다() {
        given(customerRepository.findByBrandIdAndLoginId(1L, "minsu01")).willReturn(Optional.of(member("h")));
        given(passwordHasher.matches("abcd1234", "h")).willReturn(true);

        CustomerSession session = service.login("ai-flower", " MINSU01 ", "abcd1234", "1.1.1.1");

        assertThat(session.accessToken()).isEqualTo("member-token");
        verify(tokenIssuer).issueCustomer(30L, 1L);
        verify(customerRepository, never()).saveLoginState(any());
    }

    @Test
    void 없는_아이디와_틀린_비밀번호는_같은_오류다() {
        given(customerRepository.findByBrandIdAndLoginId(1L, "minsu01")).willReturn(Optional.of(member("h")));
        given(passwordHasher.matches("wrong", "h")).willReturn(false);

        assertThatThrownBy(() -> service.login("ai-flower", "nobody", "abcd1234", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_LOGIN_FAILED);
        verify(passwordHasher).matches("abcd1234", null);
        assertThatThrownBy(() -> service.login("ai-flower", "minsu01", "wrong", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_LOGIN_FAILED);
        verify(customerRepository).saveLoginState(any());
    }

    @Test
    void 다섯_번째로_틀리면_잠기고_잠긴_동안은_맞는_비밀번호도_거부한다() {
        ShopCustomer m = member("h");
        for (int i = 0; i < 4; i++) {
            m.getAccount().recordLoginFailure(NOW);
        }
        given(customerRepository.findByBrandIdAndLoginId(1L, "minsu01")).willReturn(Optional.of(m));
        given(passwordHasher.matches("wrong", "h")).willReturn(false);
        given(passwordHasher.matches("abcd1234", "h")).willReturn(true);

        assertThatThrownBy(() -> service.login("ai-flower", "minsu01", "wrong", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_LOCKED);
        assertThatThrownBy(() -> service.login("ai-flower", "minsu01", "abcd1234", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_LOCKED);
        verify(tokenIssuer, never()).issueCustomer(any(), any());
    }

    @Test
    void 내_정보는_토큰_브랜드가_경로_브랜드와_같은_회원만() {
        given(customerRepository.findByIdAndBrandId(30L, 1L)).willReturn(Optional.of(member("h")));

        assertThat(service.me("ai-flower", tok(30L, 1L)).loginId()).isEqualTo("minsu01");
        assertThatThrownBy(() -> service.me("ai-flower", tok(30L, 2L)))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_UNAUTHORIZED);
        assertThatThrownBy(() -> service.me("ai-flower", tok(31L, 1L)))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_UNAUTHORIZED);
    }

    @Test
    void 지금_계정으로_가입하기_전에_발급된_토큰은_거부한다() {
        given(customerRepository.findByIdAndBrandId(30L, 1L)).willReturn(Optional.of(member("h")));
        var before = new com.greenlink.shopcore.application.customerauth.dto.CustomerToken(30L, 1L,
            NOW.minusDays(1).atZone(ZONE).toInstant());
        // 가입과 같은 초에 발급된 토큰(JWT iat 는 초 단위)은 통과
        var sameSecond = new com.greenlink.shopcore.application.customerauth.dto.CustomerToken(30L, 1L,
            NOW.atZone(ZONE).toInstant());

        assertThatThrownBy(() -> service.me("ai-flower", before))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_UNAUTHORIZED);
        assertThat(service.me("ai-flower", sameSecond).loginId()).isEqualTo("minsu01");
    }

    @Test
    void 내_주문은_회원_고객의_최근_주문이다() {
        given(customerRepository.findByIdAndBrandId(30L, 1L)).willReturn(Optional.of(member("h")));

        service.myOrders("ai-flower", tok(30L, 1L));

        verify(orderRepository).findRecentByCustomer(1L, 30L, CustomerAuthService.MY_ORDERS_LIMIT);
    }

    @Test
    void 비회원_고객_id로는_내_정보를_볼_수_없다() {
        given(customerRepository.findByIdAndBrandId(12L, 1L)).willReturn(Optional.of(
            ShopCustomer.restore(12L, 1L, 7L, PHONE, "주문자", ShopCustomerType.GUEST, null, null, null, null, NOW, NOW)));

        assertThatThrownBy(() -> service.me("ai-flower", tok(12L, 1L)))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_UNAUTHORIZED);
        verify(orderRepository, never()).findRecentByCustomer(any(), any(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void 카카오로만_가입한_회원은_아이디_로그인을_할_수_없다() {
        MemberAccount kakaoOnly = MemberAccount.kakao("k1", MemberProfile.EMPTY,
            new MemberConsent("v1", "v1", NOW, null, false, null), NOW);
        given(customerRepository.findByBrandIdAndLoginId(any(), any())).willReturn(Optional.of(
            ShopCustomer.restore(30L, 1L, 7L, PHONE, "김민수", ShopCustomerType.MEMBER, null, null, null, null, NOW, null)
                .withAccount(kakaoOnly)));

        assertThatThrownBy(() -> service.login("ai-flower", "k1", "abcd1234", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_LOGIN_FAILED);
    }

    @Test
    void 휴대폰_인증으로_비밀번호를_새로_정하고_잠금을_푼다() {
        ShopCustomer locked = ShopCustomer.restore(30L, 1L, 7L, PHONE, "김민수", ShopCustomerType.MEMBER, null, null, null,
            null, NOW, null).withAccount(new MemberAccount("minsu01", "old-hash", MemberProfile.EMPTY,
            new MemberConsent("v1", "v1", NOW, null, false, null), NOW, 3, NOW.plusMinutes(5)));
        given(customerRepository.findByBrandIdAndPhone(1L, PHONE)).willReturn(Optional.of(locked));

        String loginId = service.resetPassword("ai-flower", "010-1234-5678", "verify-token", "abcd1234", "1.1.1.1");

        assertThat(loginId).isEqualTo("minsu01");
        verify(phoneVerification).consume(1L, PHONE, "verify-token");
        ArgumentCaptor<ShopCustomer> saved = ArgumentCaptor.forClass(ShopCustomer.class);
        verify(customerRepository).savePassword(saved.capture());
        MemberAccount account = saved.getValue().getAccount();
        assertThat(account.getPasswordHash()).isEqualTo("bcrypt-hash");
        assertThat(account.getFailedLoginCount()).isZero();
        assertThat(account.isLocked(NOW)).isFalse();
    }

    @Test
    void 비밀번호를_재설정하면_이전에_발급된_토큰은_모두_끊긴다() {
        LocalDateTime joined = NOW.minusDays(1);
        ShopCustomer member = ShopCustomer.restore(30L, 1L, 7L, PHONE, "김민수", ShopCustomerType.MEMBER, null, null, null,
            null, joined, null).withAccount(new MemberAccount("minsu01", "old-hash", MemberProfile.EMPTY,
            new MemberConsent("v1", "v1", joined, null, false, null), joined, 0, null));
        given(customerRepository.findByBrandIdAndPhone(1L, PHONE)).willReturn(Optional.of(member));
        given(customerRepository.findByIdAndBrandId(30L, 1L)).willReturn(Optional.of(member));
        var before = new com.greenlink.shopcore.application.customerauth.dto.CustomerToken(30L, 1L,
            NOW.minusHours(1).atZone(ZONE).toInstant());
        assertThat(service.me("ai-flower", before).loginId()).isEqualTo("minsu01");

        service.resetPassword("ai-flower", PHONE, "verify-token", "abcd1234", "1.1.1.1");

        assertThat(member.getAccount().getTokensRevokedAt()).isEqualTo(NOW);
        assertThatThrownBy(() -> service.me("ai-flower", before))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_UNAUTHORIZED);
        assertThat(service.me("ai-flower", tok(30L, 1L)).loginId()).isEqualTo("minsu01");
    }

    @Test
    void 가입한_회원이_없거나_비회원이면_토큰을_쓰기_전에_거부한다() {
        assertThatThrownBy(() -> service.resetPassword("ai-flower", PHONE, "verify-token", "abcd1234", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_ACCOUNT_NOT_FOUND);

        given(customerRepository.findByBrandIdAndPhone(1L, PHONE)).willReturn(Optional.of(ShopCustomer.restore(12L, 1L, 7L,
            PHONE, "주문자", ShopCustomerType.GUEST, null, null, null, null, NOW, NOW)));
        assertThatThrownBy(() -> service.resetPassword("ai-flower", PHONE, "verify-token", "abcd1234", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_ACCOUNT_NOT_FOUND);
        verify(phoneVerification, never()).consume(any(), any(), any());
        verify(customerRepository, never()).savePassword(any());
    }

    @Test
    void 카카오로만_가입한_회원은_비밀번호를_정할_수_없다() {
        given(customerRepository.findByBrandIdAndPhone(1L, PHONE)).willReturn(Optional.of(
            ShopCustomer.restore(30L, 1L, 7L, PHONE, "김민수", ShopCustomerType.MEMBER, null, null, null, null, NOW, null)
                .withAccount(MemberAccount.kakao("k1", MemberProfile.EMPTY,
                    new MemberConsent("v1", "v1", NOW, null, false, null), NOW))));

        assertThatThrownBy(() -> service.resetPassword("ai-flower", PHONE, "verify-token", "abcd1234", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_KAKAO_ONLY);
        verify(phoneVerification, never()).consume(any(), any(), any());
    }

    @Test
    void 비밀번호_형식이_틀리면_토큰을_쓰기_전에_거부한다() {
        given(customerRepository.findByBrandIdAndPhone(1L, PHONE)).willReturn(Optional.of(member("old-hash")));

        for (String bad : new String[]{"abcdefgh", "12345678", "ab12", null}) {
            assertThatThrownBy(() -> service.resetPassword("ai-flower", PHONE, "verify-token", bad, "1.1.1.1"))
                .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_PASSWORD_INVALID);
        }
        verify(phoneVerification, never()).consume(any(), any(), any());
    }

    @Test
    void 인증_토큰이_맞지_않으면_비밀번호를_바꾸지_않는다() {
        given(customerRepository.findByBrandIdAndPhone(1L, PHONE)).willReturn(Optional.of(member("old-hash")));
        doThrow(new ShopBusinessException(ShopErrorCode.PHONE_VERIFICATION_REQUIRED))
            .when(phoneVerification).consume(1L, PHONE, "wrong");

        assertThatThrownBy(() -> service.resetPassword("ai-flower", PHONE, "wrong", "abcd1234", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        verify(customerRepository, never()).savePassword(any());
    }

    @Test
    void 재설정_한도를_넘으면_거부한다() {
        given(rateLimiter.tryAcquire(SignupRateLimiter.Bucket.CUSTOMER_PASSWORD_RESET, "1.1.1.1")).willReturn(false);

        assertThatThrownBy(() -> service.resetPassword("ai-flower", PHONE, "verify-token", "abcd1234", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_RATE_LIMITED);
    }

    @Test
    void 인증_토큰이_없으면_가입_여부를_알리지_않는다() {
        given(customerRepository.findByBrandIdAndPhone(1L, PHONE)).willReturn(Optional.of(member("old-hash")));
        doThrow(new ShopBusinessException(ShopErrorCode.PHONE_VERIFICATION_REQUIRED))
            .when(phoneVerification).requireValid(1L, PHONE, "forged");

        assertThatThrownBy(() -> service.resetPassword("ai-flower", PHONE, "forged", "abcd1234", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        assertThatThrownBy(() -> service.signup("ai-flower", new CustomerSignupCommand("minsu02", "abcd1234", "김민수",
                PHONE, "forged", true, true, true, false, false, "v1", "v1", null, null, null, null), "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        verify(customerRepository, never()).findByBrandIdAndPhone(any(), any());
    }

    @Test
    void 비밀번호_실패_횟수를_남기는_메서드는_업무_예외로_되돌리지_않는다() throws Exception {
        // 실패 횟수를 저장한 뒤 예외를 던지므로 되돌리면 잠금이 걸리지 않는다
        for (var m : new java.lang.reflect.Method[]{
            CustomerAuthService.class.getMethod("login", String.class, String.class, String.class, String.class),
            CustomerAccountService.class.getMethod("changePassword", String.class,
                com.greenlink.shopcore.application.customerauth.dto.CustomerToken.class, String.class, String.class, String.class),
            CustomerAccountService.class.getMethod("withdraw", String.class,
                com.greenlink.shopcore.application.customerauth.dto.CustomerToken.class, String.class, String.class)}) {
            var tx = m.getAnnotation(org.springframework.transaction.annotation.Transactional.class);
            assertThat(tx.noRollbackFor()).as(m.getName()).contains(ShopBusinessException.class);
        }
    }
}
