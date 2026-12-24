package com.greenlink.shop.security;

import java.util.Optional;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.application.access.usecase.AdminAccessStateQuery;
import com.greenlink.shopcore.application.access.dto.AdminAccessState;
import com.greenlink.shopcore.domain.auth.TokenScope;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class ShopJwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final ShopJwtProvider jwtProvider;
    private final AdminAccessStateQuery accessState;

    public ShopJwtAuthenticationFilter(ShopJwtProvider jwtProvider, AdminAccessStateQuery accessState) {
        this.jwtProvider = jwtProvider;
        this.accessState = accessState;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith(BEARER)) {
            String token = header.substring(BEARER.length());
            jwtProvider.parseCustomer(token).ifPresent(customer -> SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(customer, null, List.of(new SimpleGrantedAuthority("SCOPE_CUSTOMER")))));
            jwtProvider.parse(token).flatMap(this::withCurrentState).ifPresent(principal -> {
                List<GrantedAuthority> authorities = new ArrayList<>();
                authorities.add(new SimpleGrantedAuthority(
                    principal.scope() == TokenScope.FULL ? "SCOPE_FULL" : "SCOPE_LIMITED"));
                if (principal.scope() == TokenScope.FULL) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_" + principal.role().name()));
                }
                SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(principal, null, authorities));
            });
        }
        filterChain.doFilter(request, response);
    }

    /**
     * 정식(FULL) 토큰이면 역할·회사를 토큰이 아니라 DB 기준 현재 상태로 바꾼다(#1066, 캐시라 매 요청 DB 조회 없음).
     * 정지·삭제 등으로 승인 상태가 아니면 인증하지 않는다(401 → 화면은 토큰 갱신 실패로 로그아웃).
     * 슈퍼관리자는 온우림 계정 기준이라 토큰 그대로.
     */
    private Optional<ShopPrincipal> withCurrentState(ShopPrincipal principal) {
        if (principal.scope() != TokenScope.FULL || principal.role() == ShopRole.SUPER_ADMIN) {
            return Optional.of(principal);
        }
        return accessState.current(principal.adminId())
            .filter(AdminAccessState::active)
            .map(state -> new ShopPrincipal(principal.adminId(), state.companyId(), state.role(), TokenScope.FULL));
    }
}
