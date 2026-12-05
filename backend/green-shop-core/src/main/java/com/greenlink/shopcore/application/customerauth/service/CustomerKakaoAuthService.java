package com.greenlink.shopcore.application.customerauth.service;

import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import com.greenlink.shopcore.application.customerauth.dto.CustomerMember;
import com.greenlink.shopcore.application.customerauth.dto.CustomerSession;
import com.greenlink.shopcore.application.customerauth.dto.KakaoUser;
import com.greenlink.shopcore.application.customerauth.port.CustomerTokenIssuer;
import com.greenlink.shopcore.application.customerauth.port.KakaoOAuthClient;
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

/**
 * wreath 카카오 간편로그인. 우리 가입 화면 없이 카카오 동의만으로 가입된다.
 * 필수 약관·개인정보는 버튼 아래 고지로 동의한 것으로 기록하고, 선택 정보는 카카오에서 동의해 온 값만 저장한다.
 * 카카오 호출(토큰 교환·사용자 정보) 동안 DB 커넥션을 잡지 않도록 트랜잭션은 저장(KakaoMemberRegistrar)에만 둔다.
 */
@Service
public class CustomerKakaoAuthService implements CustomerKakaoAuthUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(CustomerKakaoAuthService.class);

    private final ShopBrandRepository brandRepository;
    private final SiteSettingQuery siteSettings;
    private final KakaoOAuthClient kakao;
    private final KakaoMemberRegistrar registrar;
    private final CustomerTokenIssuer tokenIssuer;
    private final SignupRateLimiter rateLimiter;
    private final Clock clock;
    private final String termsVersion;
    private final String privacyVersion;

    @SuppressWarnings("java:S107")
    public CustomerKakaoAuthService(ShopBrandRepository brandRepository, SiteSettingQuery siteSettings,
                                    KakaoOAuthClient kakao, KakaoMemberRegistrar registrar,
                                    CustomerTokenIssuer tokenIssuer, SignupRateLimiter rateLimiter, Clock clock,
                                    @Value("${shop.customer.terms-version:v1}") String termsVersion,
                                    @Value("${shop.customer.privacy-version:v1}") String privacyVersion) {
        this.brandRepository = brandRepository;
        this.siteSettings = siteSettings;
        this.kakao = kakao;
        this.registrar = registrar;
        this.tokenIssuer = tokenIssuer;
        this.rateLimiter = rateLimiter;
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
    public CustomerSession login(String slug, String code, String redirectUri, String clientKey) {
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
        String phone = KakaoUserMapper.phone(user.phone());
        if (phone == null) {
            throw new ShopBusinessException(ShopErrorCode.KAKAO_PHONE_REQUIRED);
        }

        LocalDateTime now = LocalDateTime.now(clock);
        MemberProfile profile = KakaoUserMapper.profile(user, now.toLocalDate());
        boolean optional = KakaoUserMapper.hasAny(profile);
        MemberConsent consent = new MemberConsent(termsVersion, privacyVersion, now, optional ? now : null, false, null);
        MemberAccount account = MemberAccount.kakao(user.id(), profile, consent, now);
        String name = user.name() == null ? "" : user.name().strip();

        ShopCustomer member;
        try {
            member = registrar.register(brand, phone, name, account, now);
        } catch (DataIntegrityViolationException first) {
            // 같은 카카오 계정·같은 번호 동시 첫 로그인: 먼저 만들어진 회원을 찾는다
            member = registrar.register(brand, phone, name, account, now);
        }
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
