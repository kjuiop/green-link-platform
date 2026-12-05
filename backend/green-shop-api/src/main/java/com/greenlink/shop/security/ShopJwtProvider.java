package com.greenlink.shop.security;

import com.greenlink.shopcore.application.auth.port.AccessTokenIssuer;
import com.greenlink.shopcore.application.customerauth.port.CustomerTokenIssuer;
import org.springframework.beans.factory.annotation.Autowired;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.auth.TokenScope;
import io.jsonwebtoken.Jwts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;

import io.jsonwebtoken.security.Keys;

@Component
public class ShopJwtProvider implements AccessTokenIssuer, CustomerTokenIssuer {

    private static final String CLAIM_SCOPE = "scope";
    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_COMPANY_ID = "cid";
    private static final String CLAIM_BRAND_ID = "bid";
    /** 회원 토큰 scope. TokenScope(관리자)에 없는 값이라 관리자 토큰으로 읽히지 않는다 */
    static final String CUSTOMER_SCOPE = "CUSTOMER";
    private static final long DEFAULT_CUSTOMER_DAYS = 14;

    private final SecretKey key;
    private final long expirationMillis;
    private final long customerExpirationMillis;

    public ShopJwtProvider(String secret, long expirationMillis) {
        this(secret, expirationMillis, DEFAULT_CUSTOMER_DAYS);
    }

    @Autowired
    public ShopJwtProvider(@Value("${jwt.secret}") String secret,
                           @Value("${jwt.expiration}") long expirationMillis,
                           @Value("${shop.customer-jwt.expiration-days:14}") long customerExpirationDays) {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("jwt.secret must be at least 32 bytes");
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.expirationMillis = expirationMillis;
        this.customerExpirationMillis = java.time.Duration.ofDays(customerExpirationDays).toMillis();
    }

    /** 회원 토큰: subject=고객 id, bid=브랜드 id, scope=CUSTOMER. 재발급 없이 만료되면 다시 로그인. */
    @Override
    public String issueCustomer(Long customerId, Long brandId) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
            .subject(String.valueOf(customerId))
            .claim(CLAIM_SCOPE, CUSTOMER_SCOPE)
            .claim(CLAIM_BRAND_ID, brandId)
            .issuedAt(new Date(now))
            .expiration(new Date(now + customerExpirationMillis))
            .signWith(key)
            .compact();
    }

    /** 회원 토큰만 읽는다(관리자 토큰이면 empty). */
    public Optional<ShopCustomerPrincipal> parseCustomer(String token) {
        try {
            var payload = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            if (!CUSTOMER_SCOPE.equals(payload.get(CLAIM_SCOPE, String.class))) {
                return Optional.empty();
            }
            Number brandClaim = payload.get(CLAIM_BRAND_ID, Number.class);
            if (brandClaim == null) {
                return Optional.empty();
            }
            var issuedAt = payload.getIssuedAt();
            return Optional.of(new ShopCustomerPrincipal(Long.valueOf(payload.getSubject()), brandClaim.longValue(),
                issuedAt == null ? null : issuedAt.toInstant()));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    @Override
    public String issue(Long adminId, Long companyId, ShopRole role, TokenScope scope) {
        long now = System.currentTimeMillis();
        var builder = Jwts.builder()
            .subject(String.valueOf(adminId))
            .claim(CLAIM_SCOPE, scope.name())
            .issuedAt(new Date(now))
            .expiration(new Date(now + expirationMillis));
        if (companyId != null) {
            builder.claim(CLAIM_COMPANY_ID, companyId);
        }
        if (role != null) {
            builder.claim(CLAIM_ROLE, role.name());
        }
        return builder.signWith(key).compact();
    }

    public Optional<ShopPrincipal> parse(String token) {
        try {
            var payload = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            TokenScope scope = TokenScope.valueOf(payload.get(CLAIM_SCOPE, String.class));
            String roleClaim = payload.get(CLAIM_ROLE, String.class);
            ShopRole role = roleClaim == null ? null : ShopRole.valueOf(roleClaim);
            if (scope == TokenScope.FULL && role == null) {
                return Optional.empty();
            }
            Number companyClaim = payload.get(CLAIM_COMPANY_ID, Number.class);
            Long companyId = companyClaim == null ? null : companyClaim.longValue();
            return Optional.of(new ShopPrincipal(Long.valueOf(payload.getSubject()), companyId, role, scope));
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
