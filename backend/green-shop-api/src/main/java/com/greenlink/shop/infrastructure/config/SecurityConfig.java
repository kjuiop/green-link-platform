package com.greenlink.shop.infrastructure.config;

import com.greenlink.shop.security.ShopJwtAuthenticationFilter;
import com.greenlink.shop.security.ShopJwtProvider;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import com.greenlink.shop.security.ShopMenuAuthorizationManager;
import com.greenlink.shopcore.application.access.usecase.AdminAccessStateQuery;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.nio.charset.StandardCharsets;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String UNAUTHORIZED_BODY =
        "{\"code\":\"SHOP_AUTH_401\",\"message\":\"인증이 필요합니다.\"}";
    private static final String FORBIDDEN_BODY =
        "{\"code\":\"SHOP_AUTH_403\",\"message\":\"접근 권한이 없습니다.\"}";

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ShopJwtProvider jwtProvider,
                                                   ShopMenuAuthorizationManager menuAuthorization,
                                                   AdminAccessStateQuery accessState) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable())
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .addFilterBefore(new ShopJwtAuthenticationFilter(jwtProvider, accessState), UsernamePasswordAuthenticationFilter.class)
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, e) -> writeJson(res, HttpServletResponse.SC_UNAUTHORIZED, UNAUTHORIZED_BODY))
                .accessDeniedHandler((req, res, e) -> writeJson(res, HttpServletResponse.SC_FORBIDDEN, FORBIDDEN_BODY)))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health", "/actuator/health/**", "/api/ping").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/signup", "/api/auth/password-setup").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/auth/business-numbers/*/exists").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/shop/brands/*/products",
                    "/api/shop/brands/*/regions", "/api/shop/brands/*/vendors").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/shop/brands/*/orders", "/api/shop/brands/*/orders/lookup").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/shop/brands/*/ai/read-event",
                    "/api/shop/brands/*/ai/read-event-image", "/api/shop/brands/*/ai/interpret",
                    "/api/shop/brands/*/conversations/*/messages", "/api/shop/brands/*/places/search",
                    "/api/shop/brands/*/phone-verifications", "/api/shop/brands/*/phone-verifications/confirm",
                    "/api/shop/brands/*/customers/signup", "/api/shop/brands/*/customers/login",
                    "/api/shop/brands/*/customers/kakao/login", "/api/shop/brands/*/customers/kakao/complete", "/api/shop/brands/*/customers/password-reset",
                    "/api/shop/brands/*/orders/*/payment/confirm").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/shop/brands/*/customers/kakao/authorize-url",
                    "/api/shop/brands/*/payment-config").permitAll()
                // 회원 토큰 전용(관리자 토큰 불가). 경로 브랜드와 토큰 브랜드 일치는 서비스가 본다
                .requestMatchers(HttpMethod.GET, "/api/shop/brands/*/customers/me", "/api/shop/brands/*/customers/me/orders",
                    "/api/shop/brands/*/customers/me/points", "/api/shop/brands/*/customers/me/senders")
                    .hasAuthority("SCOPE_CUSTOMER")
                .requestMatchers(HttpMethod.PATCH, "/api/shop/brands/*/customers/me").hasAuthority("SCOPE_CUSTOMER")
                .requestMatchers(HttpMethod.POST, "/api/shop/brands/*/customers/me/password",
                    "/api/shop/brands/*/customers/me/phone", "/api/shop/brands/*/customers/me/withdraw")
                    .hasAuthority("SCOPE_CUSTOMER")
                .requestMatchers(HttpMethod.POST, "/api/auth/refresh").hasAnyAuthority("SCOPE_FULL", "SCOPE_LIMITED")
                .requestMatchers(HttpMethod.GET, "/api/me", "/api/access-requests/brands").hasAnyAuthority("SCOPE_FULL", "SCOPE_LIMITED")
                .requestMatchers(HttpMethod.POST, "/api/access-requests").hasAnyAuthority("SCOPE_FULL", "SCOPE_LIMITED")
                // 슈퍼 전용 바닥 — 메뉴 설정을 잘못 바꿔도 열리지 않는다(슈퍼는 메뉴 권한도 항상 통과)
                .requestMatchers("/api/admin/**").hasAuthority("ROLE_SUPER_ADMIN")
                // 나머지 관리 API 는 메뉴로 부여된 권한(DB)으로 판단(#1064)
                .anyRequest().access(menuAuthorization)
            );
        return http.build();
    }

    // 기본 사용자 자동 생성(콘솔에 임시 비밀번호 출력)을 막기 위한 빈 저장소
    @Bean
    public InMemoryUserDetailsManager userDetailsService() {
        return new InMemoryUserDetailsManager();
    }

    private static void writeJson(HttpServletResponse res, int status, String body) throws java.io.IOException {
        res.setStatus(status);
        res.setContentType("application/json;charset=UTF-8");
        res.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
    }
}
