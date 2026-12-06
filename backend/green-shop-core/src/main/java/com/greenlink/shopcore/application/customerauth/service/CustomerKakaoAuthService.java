package com.greenlink.shopcore.application.customerauth.service;

import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import com.greenlink.shopcore.application.customerauth.dto.CustomerMember;
import com.greenlink.shopcore.application.customerauth.dto.CustomerSession;
import com.greenlink.shopcore.application.customerauth.dto.KakaoLoginResult;
import com.greenlink.shopcore.application.customerauth.dto.KakaoUser;
import com.greenlink.shopcore.application.customerauth.port.CustomerTokenIssuer;
import com.greenlink.shopcore.application.customerauth.port.KakaoOAuthClient;
import com.greenlink.shopcore.application.customerauth.port.KakaoSignupTicketCodec;
import com.greenlink.shopcore.application.phoneverification.usecase.PhoneVerificationUseCase;
import com.greenlink.shopcore.application.customerauth.usecase.CustomerKakaoAuthUseCase;
import com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingQuery;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.customer.model.MemberAccount;
import com.greenlink.shopcore.domain.customer.model.MemberConsent;
import com.greenlink.shopcore.domain.customer.model.MemberProfile;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

/**
 * wreath 카카오 간편로그인. 우리 가입 화면 없이 카카오 동의만으로 가입된다.
 * 필수 약관·개인정보는 버튼 아래 고지로 동의한 것으로 기록하고, 선택 정보는 카카오에서 동의해 온 값만 저장한다.
 * 카카오 호출(토큰 교환·사용자 정보) 동안 DB 커넥션을 잡지 않도록 트랜잭션은 저장(KakaoMemberRegistrar)에만 둔다.
 */
@Service
public class CustomerKakaoAuthService implements CustomerKakaoAuthUseCase {

    private static final int NAME_MAX = 50;
    private static final Logger LOG = LoggerFactory.getLogger(CustomerKakaoAuthService.class);

    private final ShopBrandRepository brandRepository;
    private final SiteSettingQuery siteSettings;
    private final KakaoOAuthClient kakao;
    private final KakaoMemberRegistrar registrar;
    private final CustomerTokenIssuer tokenIssuer;
    private final SignupRateLimiter rateLimiter;
    private final KakaoSignupTicketCodec ticketCodec;
    private final PhoneVerificationUseCase phoneVerification;
    private final Clock clock;
    private final String termsVersion;
    private final String privacyVersion;

    @SuppressWarnings("java:S107")
    public CustomerKakaoAuthService(ShopBrandRepository brandRepository, SiteSettingQuery siteSettings,
                                    KakaoOAuthClient kakao, KakaoMemberRegistrar registrar,
                                    CustomerTokenIssuer tokenIssuer, SignupRateLimiter rateLimiter,
                                    KakaoSignupTicketCodec ticketCodec, PhoneVerificationUseCase phoneVerification,
                                    Clock clock,
                                    @Value("${shop.customer.terms-version:v1}") String termsVersion,
                                    @Value("${shop.customer.privacy-version:v1}") String privacyVersion) {
        this.brandRepository = brandRepository;
        this.siteSettings = siteSettings;
        this.kakao = kakao;
        this.registrar = registrar;
        this.tokenIssuer = tokenIssuer;
        this.rateLimiter = rateLimiter;
        this.ticketCodec = ticketCodec;
        this.phoneVerification = phoneVerification;
        this.clock = clock;
        this.termsVersion = termsVersion;
        this.privacyVersion = privacyVersion;
    }

    @Override
    public String authorizeUrl(String slug, String redirectUri, String state) {
        findBrand(slug);
        if (redirectUri == null || redirectUri.isBlank() || state == null || state.isBlank()) {
            throw new ShopBusinessException(ShopErrorCode.KAKAO_LOGIN_FAILED);
        }
        return kakao.authorizeUrl(clientId(), redirectUri, state);
    }

    @Override
    public KakaoLoginResult login(String slug, String code, String redirectUri, String clientKey) {
        if (!rateLimiter.tryAcquire(Bucket.CUSTOMER_LOGIN, clientKey)) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_RATE_LIMITED);
        }
        ShopBrand brand = findBrand(slug);
        if (code == null || code.isBlank() || redirectUri == null || redirectUri.isBlank()) {
            throw new ShopBusinessException(ShopErrorCode.KAKAO_LOGIN_FAILED);
        }
        String clientId = clientId();
        String secret = siteSettings.value(SiteSettingKey.KAKAO_CLIENT_SECRET).orElse("");
        KakaoUser user;
        try {
            user = kakao.fetchUser(kakao.exchangeToken(clientId, secret, redirectUri, code));
        } catch (ShopBusinessException e) {
            throw e;
        } catch (RuntimeException e) {
            LOG.warn("[카카오 로그인 실패] brandId={} reason={}", brand.getId(), e.getMessage());
            throw new ShopBusinessException(ShopErrorCode.KAKAO_LOGIN_FAILED);
        }
        if (user == null || user.id() == null || user.id().isBlank()) {
            throw new ShopBusinessException(ShopErrorCode.KAKAO_LOGIN_FAILED);
        }
        // 이미 이 카카오로 가입한 회원은 번호 없이 로그인(번호를 문자 인증으로 받아 가입한 회원 포함)
        var linked = registrar.findLinked(brand, user.id());
        if (linked.isPresent()) {
            return KakaoLoginResult.signedIn(session(linked.get(), brand));
        }
        String phone = KakaoUserMapper.phone(user.phone());
        String name = kakaoName(user);
        if (phone == null || name.isEmpty()) {
            // 카카오가 번호나 이름을 주지 않았다(동의 항목 미승인·미동의) → 없는 값만 받아 이어서 가입
            return KakaoLoginResult.signupRequired(phone == null, name.isEmpty(),
                ticketCodec.issueTicket(brand.getId(), user));
        }
        return KakaoLoginResult.signedIn(register(brand, user, phone, name));
    }

    @Override
    public CustomerSession completeSignup(String slug, String signupTicket, String name, String phone,
                                          String verificationToken, String clientKey) {
        if (!rateLimiter.tryAcquire(Bucket.CUSTOMER_LOGIN, clientKey)) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_RATE_LIMITED);
        }
        ShopBrand brand = findBrand(slug);
        KakaoUser user = (signupTicket == null || signupTicket.isBlank() ? Optional.<KakaoSignupTicketCodec.KakaoSignupTicket>empty()
                : ticketCodec.parseTicket(signupTicket))
            .filter(t -> brand.getId().equals(t.brandId()))
            .map(KakaoSignupTicketCodec.KakaoSignupTicket::user)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.KAKAO_SIGNUP_EXPIRED));
        // 카카오가 준 값은 그대로, 없는 값만 입력받은 값을 쓴다
        String memberName = kakaoName(user);
        if (memberName.isEmpty()) {
            memberName = name == null ? "" : name.strip();
            if (memberName.isEmpty() || memberName.length() > NAME_MAX) {
                throw new ShopBusinessException(ShopErrorCode.CUSTOMER_NAME_INVALID);
            }
        }
        String digits = KakaoUserMapper.phone(user.phone());
        boolean verifyPhone = digits == null;
        if (verifyPhone) {
            digits = KakaoUserMapper.phone(phone);
            if (digits == null) {
                throw new ShopBusinessException(ShopErrorCode.CUSTOMER_PHONE_INVALID);
            }
            phoneVerification.requireValid(brand.getId(), digits, verificationToken);
        }
        // 대기표를 받은 사이에 같은 카카오로 가입이 끝났으면 그 회원으로 로그인(인증은 쓰지 않음)
        var linked = registrar.findLinked(brand, user.id());
        if (linked.isPresent()) {
            return session(linked.get(), brand);
        }
        if (verifyPhone) {
            phoneVerification.consume(brand.getId(), digits, verificationToken);
        }
        return register(brand, user, digits, memberName);
    }

    /** 카카오 값으로 회원 찾기/만들기. 필수 약관은 버튼 아래 고지로 동의, 선택 정보는 카카오에서 동의한 값만 */
    private static String kakaoName(KakaoUser user) {
        return user.name() == null ? "" : user.name().strip();
    }

    private CustomerSession register(ShopBrand brand, KakaoUser user, String phone, String name) {
        LocalDateTime now = LocalDateTime.now(clock);
        MemberProfile profile = KakaoUserMapper.profile(user, now.toLocalDate());
        boolean optional = KakaoUserMapper.hasAny(profile);
        MemberConsent consent = new MemberConsent(termsVersion, privacyVersion, now, optional ? now : null, false, null);
        MemberAccount account = MemberAccount.kakao(user.id(), profile, consent, now);

        ShopCustomer member;
        try {
            member = registrar.register(brand, phone, name, account, now);
        } catch (DataIntegrityViolationException first) {
            // 같은 카카오 계정·같은 번호 동시 첫 로그인: 먼저 만들어진 회원을 찾는다
            member = registrar.register(brand, phone, name, account, now);
        }
        return session(member, brand);
    }

    private CustomerSession session(ShopCustomer member, ShopBrand brand) {
        return new CustomerSession(tokenIssuer.issueCustomer(member.getId(), brand.getId()), CustomerMember.from(member));
    }

    private String clientId() {
        return siteSettings.value(SiteSettingKey.KAKAO_REST_API_KEY)
            .filter(v -> !v.isBlank())
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.KAKAO_LOGIN_UNAVAILABLE));
    }

    private ShopBrand findBrand(String slug) {
        String normalized = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
        return brandRepository.findBySlug(normalized)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));
    }
}
