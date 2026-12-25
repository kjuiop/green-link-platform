package com.greenlink.shopcore.application.customerauth.service;

import com.greenlink.shopcore.application.point.service.ShopPointLedger;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.customerauth.dto.CustomerMember;
import com.greenlink.shopcore.application.customerauth.dto.CustomerProfileUpdate;
import com.greenlink.shopcore.application.customerauth.dto.CustomerSession;
import com.greenlink.shopcore.application.customerauth.dto.CustomerToken;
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

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CustomerAccountServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime JOINED = LocalDateTime.of(2026, 12, 1, 9, 0);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 10, 0);
    private static final String PHONE = "01012345678";
    private static final CustomerToken TOKEN = new CustomerToken(30L, 1L, NOW.minusHours(1).atZone(ZONE).toInstant());

    @Mock ShopBrandRepository brandRepository;
    @Mock ShopCustomerRepository customerRepository;
    @Mock CustomerPasswordHasher passwordHasher;
    @Mock SignupRateLimiter rateLimiter;
    @Mock CustomerTokenIssuer tokenIssuer;
    @Mock PhoneVerificationUseCase phoneVerification;
    @Mock ShopOrderRepository orderRepository;
    @Mock ShopPointLedger pointLedger;
    @Mock com.greenlink.shopcore.domain.customer.port.ShopCustomerContactRepository contactRepository;

    CustomerAccountService service;
    ShopCustomer member;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        service = new CustomerAccountService(new CustomerTokenResolver(brandRepository, customerRepository, clock),
            customerRepository, passwordHasher, tokenIssuer, rateLimiter, phoneVerification, orderRepository, pointLedger, clock,
            contactRepository);
        given(brandRepository.findBySlug("ai-flower")).willReturn(Optional.of(ShopBrand.of(1L, 7L, "AI flower", "ai-flower", null)));
        given(rateLimiter.tryAcquire(any(), any())).willReturn(true);
        given(passwordHasher.matches("abcd1234", "hash")).willReturn(true);
        given(passwordHasher.hash("efgh5678")).willReturn("new-hash");
        given(customerRepository.saveMember(any())).willAnswer(inv -> inv.getArgument(0));
        given(tokenIssuer.issueCustomer(30L, 1L)).willReturn("new-token");
        member = withAccount(new MemberAccount("minsu01", "hash", null, new MemberProfile("MALE", "30대", "0101", "1990"),
            new MemberConsent("v1", "v1", JOINED, JOINED, true, JOINED), JOINED, 0, null));
        given(customerRepository.findByIdAndBrandId(30L, 1L)).willReturn(Optional.of(member));
    }

    private static ShopCustomer withAccount(MemberAccount account) {
        return ShopCustomer.restore(30L, 1L, 7L, PHONE, "김민수", ShopCustomerType.MEMBER, null, null, null, null, JOINED, null)
            .withAccount(account);
    }

    private void kakaoOnly() {
        member = withAccount(MemberAccount.kakao("k1", MemberProfile.EMPTY,
            new MemberConsent("v1", "v1", JOINED, null, false, null), JOINED));
        given(customerRepository.findByIdAndBrandId(30L, 1L)).willReturn(Optional.of(member));
    }

    @Test
    void 이름과_선택_정보와_광고_수신을_고친다() {
        CustomerMember updated = service.updateProfile("ai-flower", TOKEN,
            new CustomerProfileUpdate(" 김민수2 ", true, "MALE", "40대", "0229", "1985", true));

        assertThat(updated.name()).isEqualTo("김민수2");
        assertThat(updated.ageRange()).isEqualTo("40대");
        assertThat(member.getAccount().getConsent().optionalAgreedAt()).isEqualTo(JOINED);
        // 광고 수신은 바뀌지 않았으니 처음 동의 시각 그대로
        assertThat(member.getAccount().getConsent().marketingAgreedAt()).isEqualTo(JOINED);
    }

    @Test
    void 선택_정보_동의를_철회하면_값을_지우고_광고_철회는_시각을_비운다() {
        CustomerMember updated = service.updateProfile("ai-flower", TOKEN,
            new CustomerProfileUpdate("김민수", false, "MALE", "40대", null, null, false));

        assertThat(updated.gender()).isNull();
        assertThat(updated.ageRange()).isNull();
        assertThat(updated.optionalAgreed()).isFalse();
        assertThat(updated.marketingAgreed()).isFalse();
        assertThat(updated.marketingAgreedAt()).isNull();
        assertThat(member.getAccount().getProfile()).isEqualTo(MemberProfile.EMPTY);
    }

    @Test
    void 광고_수신에_새로_동의하면_지금_시각을_남긴다() {
        kakaoOnly();

        CustomerMember updated = service.updateProfile("ai-flower", TOKEN,
            new CustomerProfileUpdate("김민수", true, null, "30대", null, null, true));

        assertThat(updated.marketingAgreedAt()).isEqualTo(NOW);
        assertThat(updated.optionalAgreed()).isTrue();
        assertThat(member.getAccount().getConsent().optionalAgreedAt()).isEqualTo(NOW);
    }

    @Test
    void 이름이나_선택_정보가_틀리면_거부한다() {
        assertThatThrownBy(() -> service.updateProfile("ai-flower", TOKEN,
            new CustomerProfileUpdate(" ", false, null, null, null, null, false)))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_PROFILE_INVALID);
        assertThatThrownBy(() -> service.updateProfile("ai-flower", TOKEN,
            new CustomerProfileUpdate("김민수", true, "X", null, null, null, false)))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_PROFILE_INVALID);
        verify(customerRepository, never()).saveMember(any());
    }

    @Test
    void 현재_비밀번호가_맞으면_비밀번호를_바꾸고_지금_기기에_새_토큰을_준다() {
        String accessToken = service.changePassword("ai-flower", TOKEN, "abcd1234", "efgh5678", "1.1.1.1");

        verify(customerRepository).savePassword(member);
        assertThat(member.getAccount().getPasswordHash()).isEqualTo("new-hash");
        assertThat(member.getAccount().getTokensRevokedAt()).isEqualTo(NOW);
        assertThat(accessToken).isEqualTo("new-token");
    }

    @Test
    void 비밀번호를_바꾸면_이전_토큰은_끊기고_새로_발급한_토큰은_통과한다() {
        service.changePassword("ai-flower", TOKEN, "abcd1234", "efgh5678", "1.1.1.1");

        // 다른 기기의 이전 토큰(변경 전 발급)
        assertThatThrownBy(() -> service.updateProfile("ai-flower", TOKEN,
            new CustomerProfileUpdate("김민수", false, null, null, null, null, false)))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_UNAUTHORIZED);
        // 지금 기기의 새 토큰(변경과 같은 초에 발급)
        CustomerToken fresh = new CustomerToken(30L, 1L, NOW.atZone(ZONE).toInstant());
        assertThat(service.updateProfile("ai-flower", fresh,
            new CustomerProfileUpdate("김민수", false, null, null, null, null, false)).name()).isEqualTo("김민수");
    }

    @Test
    void 현재_비밀번호가_틀리면_실패_횟수를_남기고_5번째에_잠근다() {
        for (int i = 0; i < 4; i++) {
            assertThatThrownBy(() -> service.changePassword("ai-flower", TOKEN, "wrong", "efgh5678", "1.1.1.1"))
                .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_PASSWORD_MISMATCH);
        }
        assertThatThrownBy(() -> service.withdraw("ai-flower", TOKEN, "wrong", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_LOCKED);
        // 잠긴 동안은 맞는 비밀번호도 거부
        assertThatThrownBy(() -> service.withdraw("ai-flower", TOKEN, "abcd1234", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_LOCKED);
        verify(customerRepository, never()).savePassword(any());
        verify(customerRepository, never()).saveWithdrawal(any());
        // 비밀번호가 틀리면 다른 기기 로그인을 끊지도, 새 토큰을 주지도 않는다
        assertThat(member.getAccount().getTokensRevokedAt()).isNull();
        verify(tokenIssuer, never()).issueCustomer(any(), any());
    }

    @Test
    void 새_비밀번호_형식이_틀리거나_카카오_전용이면_거부한다() {
        assertThatThrownBy(() -> service.changePassword("ai-flower", TOKEN, "abcd1234", "short", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_PASSWORD_INVALID);
        kakaoOnly();
        assertThatThrownBy(() -> service.changePassword("ai-flower", TOKEN, "", "efgh5678", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_KAKAO_ONLY);
    }

    @Test
    void 탈퇴하면_계정을_지우고_비회원으로_돌린다() {
        service.withdraw("ai-flower", TOKEN, "abcd1234", "1.1.1.1");

        ArgumentCaptor<ShopCustomer> saved = ArgumentCaptor.forClass(ShopCustomer.class);
        verify(customerRepository).saveWithdrawal(saved.capture());
        assertThat(saved.getValue().getType()).isEqualTo(ShopCustomerType.GUEST);
        assertThat(saved.getValue().getAccount()).isNull();
        assertThat(saved.getValue().getWithdrawnAt()).isEqualTo(NOW);
        assertThat(saved.getValue().getPhone()).isEqualTo(PHONE);
        var inOrder = org.mockito.Mockito.inOrder(pointLedger, customerRepository);
        inOrder.verify(pointLedger).expireAll(member, CustomerAccountService.WITHDRAW_REASON, NOW);
        inOrder.verify(customerRepository).saveWithdrawal(member);
    }

    @Test
    void 일반_회원은_비밀번호가_틀리면_탈퇴하지_않는다() {
        assertThatThrownBy(() -> service.withdraw("ai-flower", TOKEN, null, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_PASSWORD_MISMATCH);
        verify(customerRepository, never()).saveWithdrawal(any());
        verify(pointLedger, never()).expireAll(any(), any(), any());
    }

    @Test
    void 카카오_전용_회원은_비밀번호_없이_탈퇴한다() {
        kakaoOnly();

        service.withdraw("ai-flower", TOKEN, null, "1.1.1.1");

        verify(customerRepository).saveWithdrawal(member);
        verify(passwordHasher, never()).matches(any(), any());
    }

    @Test
    void 탈퇴한_뒤에는_같은_토큰을_쓸_수_없다() {
        service.withdraw("ai-flower", TOKEN, "abcd1234", "1.1.1.1");

        assertThatThrownBy(() -> service.withdraw("ai-flower", TOKEN, "abcd1234", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_UNAUTHORIZED);
    }

    @Test
    void 비밀번호_확인_한도를_넘으면_거부한다() {
        given(rateLimiter.tryAcquire(SignupRateLimiter.Bucket.CUSTOMER_LOGIN, "1.1.1.1")).willReturn(false);

        assertThatThrownBy(() -> service.withdraw("ai-flower", TOKEN, "abcd1234", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_RATE_LIMITED);
    }

    private static final String NEW_PHONE = "01098765432";

    private ShopCustomer guestWithNewPhone(String memo) {
        ShopCustomer guest = ShopCustomer.restore(40L, 1L, 7L, NEW_PHONE, "김민수", ShopCustomerType.GUEST, memo, 3L, "관리자",
            JOINED, JOINED, NOW.minusDays(1));
        given(customerRepository.findByBrandIdAndPhone(1L, NEW_PHONE)).willReturn(Optional.of(guest));
        return guest;
    }

    @Test
    void 새_번호에_기록이_없으면_번호만_바꾸고_지금_기기에_새_토큰을_준다() {
        CustomerSession session = service.changePhone("ai-flower", TOKEN, "010-9876-5432", "verify", "abcd1234", "1.1.1.1");

        assertThat(member.getPhone()).isEqualTo(NEW_PHONE);
        assertThat(member.getAccount().getTokensRevokedAt()).isEqualTo(NOW);
        assertThat(session.accessToken()).isEqualTo("new-token");
        assertThat(session.member().phone()).isEqualTo(NEW_PHONE);
        verify(phoneVerification).consume(1L, NEW_PHONE, "verify");
        verify(customerRepository).savePhone(member);
        verify(orderRepository, never()).moveToCustomer(anyLong(), anyLong(), anyLong());
        // 이전 토큰은 끊긴다
        assertThatThrownBy(() -> service.updateProfile("ai-flower", TOKEN,
            new CustomerProfileUpdate("김민수", false, null, null, null, null, false)))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_UNAUTHORIZED);
    }

    @Test
    void 새_번호의_비회원_기록은_주문을_옮기고_지운_뒤_번호를_바꾼다() {
        ShopCustomer guest = guestWithNewPhone("전화 선호");

        service.changePhone("ai-flower", TOKEN, NEW_PHONE, "verify", "abcd1234", "1.1.1.1");

        var order = org.mockito.Mockito.inOrder(orderRepository, customerRepository);
        order.verify(orderRepository).moveToCustomer(1L, 40L, 30L);
        order.verify(customerRepository).deleteGuest(guest);
        verify(pointLedger).mergeGuest(1L, 40L, 30L);
        verify(contactRepository).moveToCustomer(1L, 40L, 30L);
        order.verify(customerRepository).savePhone(member);
        assertThat(member.getPhone()).isEqualTo(NEW_PHONE);
        assertThat(member.getMemo()).isEqualTo("전화 선호");
        assertThat(member.getLastOrderAt()).isEqualTo(NOW.minusDays(1));
    }

    @Test
    void 다른_회원이_쓰는_번호나_지금_번호면_거부한다() {
        ShopCustomer other = ShopCustomer.restore(41L, 1L, 7L, NEW_PHONE, "이영희", ShopCustomerType.MEMBER, null, null, null,
            null, JOINED, null).withAccount(new MemberAccount("other01", "hash", MemberProfile.EMPTY,
            new MemberConsent("v1", "v1", JOINED, null, false, null), JOINED, 0, null));
        given(customerRepository.findByBrandIdAndPhone(1L, NEW_PHONE)).willReturn(Optional.of(other));

        assertThatThrownBy(() -> service.changePhone("ai-flower", TOKEN, NEW_PHONE, "verify", "abcd1234", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_PHONE_IN_USE);
        assertThatThrownBy(() -> service.changePhone("ai-flower", TOKEN, PHONE, "verify", "abcd1234", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_PHONE_SAME);
        verify(phoneVerification, never()).consume(any(), any(), any());
        verify(customerRepository, never()).savePhone(any());
        assertThat(member.getPhone()).isEqualTo(PHONE);
    }

    @Test
    void 새_번호_인증이_없으면_가입_여부를_보기_전에_거부한다() {
        doThrow(new ShopBusinessException(ShopErrorCode.PHONE_VERIFICATION_REQUIRED))
            .when(phoneVerification).requireValid(1L, NEW_PHONE, "forged");

        assertThatThrownBy(() -> service.changePhone("ai-flower", TOKEN, NEW_PHONE, "forged", "abcd1234", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        verify(customerRepository, never()).findByBrandIdAndPhone(anyLong(), anyString());
    }

    @Test
    void 현재_비밀번호가_틀리면_실패_횟수를_남기고_바꾸지_않는다() {
        guestWithNewPhone(null);

        assertThatThrownBy(() -> service.changePhone("ai-flower", TOKEN, NEW_PHONE, "verify", "wrong", "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_PASSWORD_MISMATCH);
        assertThat(member.getAccount().getFailedLoginCount()).isEqualTo(1);
        verify(customerRepository).saveLoginState(member);
        verify(orderRepository, never()).moveToCustomer(anyLong(), anyLong(), anyLong());
        verify(phoneVerification, never()).consume(any(), any(), any());
        assertThat(member.getPhone()).isEqualTo(PHONE);
    }

    @Test
    void 카카오_전용_회원은_비밀번호_없이_바꾼다() {
        kakaoOnly();

        service.changePhone("ai-flower", TOKEN, NEW_PHONE, "verify", null, "1.1.1.1");

        assertThat(member.getPhone()).isEqualTo(NEW_PHONE);
        verify(customerRepository).savePhone(member);
    }
}
