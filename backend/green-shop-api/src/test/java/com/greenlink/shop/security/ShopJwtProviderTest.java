package com.greenlink.shop.security;

import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.auth.TokenScope;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShopJwtProviderTest {

    private static final String SECRET = "test-secret-test-secret-test-secret-0123";

    private final ShopJwtProvider provider = new ShopJwtProvider(SECRET, 60_000);

    @Test
    void FULL_토큰은_역할과_scope를_담아_파싱된다() {
        String token = provider.issue(7L, 3L, ShopRole.PARTNER_ADMIN, TokenScope.FULL);

        var principal = provider.parse(token).orElseThrow();

        assertThat(principal.adminId()).isEqualTo(7L);
        assertThat(principal.role()).isEqualTo(ShopRole.PARTNER_ADMIN);
        assertThat(principal.companyId()).isEqualTo(3L);
        assertThat(principal.scope()).isEqualTo(TokenScope.FULL);
        assertThat(principal.superAdmin()).isFalse();
    }

    @Test
    void 브랜드_관리자_토큰도_왕복된다() {
        String token = provider.issue(8L, 3L, ShopRole.BRAND_ADMIN, TokenScope.FULL);

        var principal = provider.parse(token).orElseThrow();

        assertThat(principal.role()).isEqualTo(ShopRole.BRAND_ADMIN);
        assertThat(principal.companyId()).isEqualTo(3L);
    }

    @Test
    void 회사가_없는_슈퍼관리자_토큰은_companyId가_null이다() {
        String token = provider.issue(1L, null, ShopRole.SUPER_ADMIN, TokenScope.FULL);

        assertThat(provider.parse(token).orElseThrow().companyId()).isNull();
    }

    @Test
    void 구_SHOP_ADMIN_역할_토큰은_거부된다() {
        String token = Jwts.builder().subject("7").claim("scope", "FULL").claim("role", "SHOP_ADMIN")
            .expiration(new Date(System.currentTimeMillis() + 60_000))
            .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();

        assertThat(provider.parse(token)).isEmpty();
    }

    @Test
    void 슈퍼관리자_토큰은_superAdmin이다() {
        String token = provider.issue(1L, null, ShopRole.SUPER_ADMIN, TokenScope.FULL);

        assertThat(provider.parse(token).orElseThrow().superAdmin()).isTrue();
    }

    @Test
    void LIMITED_토큰에는_역할이_없다() {
        String token = provider.issue(7L, 3L, null, TokenScope.LIMITED);

        var principal = provider.parse(token).orElseThrow();

        assertThat(principal.role()).isNull();
        assertThat(principal.scope()).isEqualTo(TokenScope.LIMITED);
    }

    @Test
    void 만료된_토큰은_거부된다() {
        ShopJwtProvider expired = new ShopJwtProvider(SECRET, -1_000);

        assertThat(provider.parse(expired.issue(7L, 3L, ShopRole.PARTNER_ADMIN, TokenScope.FULL))).isEmpty();
    }

    @Test
    void 다른_키로_서명된_토큰은_거부된다() {
        ShopJwtProvider other = new ShopJwtProvider("other-secret-other-secret-other-secret-01", 60_000);

        assertThat(provider.parse(other.issue(7L, 3L, ShopRole.PARTNER_ADMIN, TokenScope.FULL))).isEmpty();
    }

    @Test
    void 변조되거나_형식이_잘못된_토큰은_거부된다() {
        String token = provider.issue(7L, 3L, ShopRole.PARTNER_ADMIN, TokenScope.FULL);

        assertThat(provider.parse(token + "x")).isEmpty();
        assertThat(provider.parse("not-a-jwt")).isEmpty();
    }

    @Test
    void 역할_없는_FULL_토큰은_거부된다() {
        String token = Jwts.builder().subject("7").claim("scope", "FULL")
            .expiration(new Date(System.currentTimeMillis() + 60_000))
            .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();

        assertThat(provider.parse(token)).isEmpty();
    }

    @Test
    void 시크릿이_32바이트_미만이면_기동에_실패한다() {
        assertThatThrownBy(() -> new ShopJwtProvider("short", 60_000))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 회원_토큰은_회원으로만_읽히고_관리자_토큰으로_읽히지_않는다() {
        String token = provider.issueCustomer(9L, 1L);

        ShopCustomerPrincipal principal = provider.parseCustomer(token).orElseThrow();
        assertThat(principal.customerId()).isEqualTo(9L);
        assertThat(principal.brandId()).isEqualTo(1L);
        // 발급 시각(초 단위): 가입 전에 발급된 토큰을 거르는 데 쓴다
        assertThat(principal.issuedAt()).isNotNull()
            .isBetween(java.time.Instant.now().minusSeconds(5), java.time.Instant.now().plusSeconds(1));
        assertThat(provider.parse(token)).isEmpty();
    }

    @Test
    void 관리자_토큰은_회원_토큰으로_읽히지_않는다() {
        String admin = provider.issue(5L, 7L, com.greenlink.shopcore.domain.auth.ShopRole.SUPER_ADMIN,
            com.greenlink.shopcore.domain.auth.TokenScope.FULL);

        assertThat(provider.parseCustomer(admin)).isEmpty();
        assertThat(provider.parseCustomer("garbage")).isEmpty();
    }

    @Test
    void 다른_키로_서명한_회원_토큰은_거부한다() {
        ShopJwtProvider other = new ShopJwtProvider("other-secret-other-secret-other-secret-01", 60_000);
        assertThat(provider.parseCustomer(other.issueCustomer(9L, 1L))).isEmpty();
    }

    @Test
    void 카카오_가입_대기표는_왕복되고_관리자_회원_토큰으로_읽히지_않는다() {
        var user = new com.greenlink.shopcore.application.customerauth.dto.KakaoUser(
            "k-123", "김민수", "+82 10-1234-5678", "male", "30~39", "0101", "1990");
        String ticket = provider.issueTicket(1L, user);

        var parsed = provider.parseTicket(ticket).orElseThrow();
        assertThat(parsed.brandId()).isEqualTo(1L);
        assertThat(parsed.user().id()).isEqualTo("k-123");
        assertThat(parsed.user().name()).isEqualTo("김민수");
        assertThat(parsed.user().ageRange()).isEqualTo("30~39");
        assertThat(parsed.user().phone()).isEqualTo("+82 10-1234-5678");

        assertThat(provider.parse(ticket)).isEmpty();
        assertThat(provider.parseCustomer(ticket)).isEmpty();
    }

    @Test
    void 회원_토큰과_위조된_값은_가입_대기표로_읽히지_않는다() {
        assertThat(provider.parseTicket(provider.issueCustomer(30L, 1L))).isEmpty();
        assertThat(provider.parseTicket("not-a-token")).isEmpty();
        String foreign = Jwts.builder().subject("k-1").claim("scope", "KAKAO_SIGNUP").claim("bid", 1L)
            .signWith(Keys.hmacShaKeyFor("other-secret-other-secret-other-secret-9".getBytes(StandardCharsets.UTF_8)))
            .compact();
        assertThat(provider.parseTicket(foreign)).isEmpty();
    }

    @Test
    void 만료된_가입_대기표는_읽히지_않는다() {
        String expired = Jwts.builder().subject("k-1").claim("scope", "KAKAO_SIGNUP").claim("bid", 1L)
            .expiration(new Date(System.currentTimeMillis() - 1000))
            .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
            .compact();
        assertThat(provider.parseTicket(expired)).isEmpty();
    }
}
