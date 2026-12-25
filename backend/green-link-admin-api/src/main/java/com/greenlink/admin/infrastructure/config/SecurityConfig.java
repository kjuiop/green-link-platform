package com.greenlink.admin.infrastructure.config;

import com.greenlink.admin.security.JwtAuthenticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable())
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/api/companies/search").permitAll()
                .requestMatchers("/public/**").permitAll()
                .requestMatchers("/internal/shop-auth/**").permitAll()
                .requestMatchers("/internal/shop/**").permitAll()
                .requestMatchers("/api/vendor/products", "/api/vendor/products/**").hasAnyRole("SUPER_ADMIN", "VENDOR")
                .requestMatchers("/api/vendor/**").hasRole("VENDOR")
                .requestMatchers("/api/ordering/**").hasRole("ORDERING")
                .requestMatchers("/api/settlements/**").authenticated()
                .requestMatchers("/api/points/**").authenticated()
                .requestMatchers("/api/admin/points/**").hasRole("SUPER_ADMIN")
                .requestMatchers("/api/admin/vendor-fees", "/api/admin/vendor-fees/**").hasRole("SUPER_ADMIN")
                .requestMatchers("/api/admin/region-guides", "/api/admin/region-guides/**").hasRole("SUPER_ADMIN")
                .requestMatchers("/api/admin/fax", "/api/admin/fax/**").hasRole("SUPER_ADMIN")
                .requestMatchers("/api/admin/onurim-applications", "/api/admin/onurim-applications/**").hasRole("SUPER_ADMIN")
                .requestMatchers("/api/admin/customer-orders", "/api/admin/customer-orders/**").hasAnyRole("SUPER_ADMIN", "ORDERING")
                .requestMatchers("/api/admin/settings/settlements", "/api/admin/settings/settlements/**").hasRole("SUPER_ADMIN")
                .requestMatchers("/api/admin/companies", "/api/admin/companies/**").hasRole("SUPER_ADMIN")
                .requestMatchers("/api/admin/**").hasAnyRole("SUPER_ADMIN", "ORDERING")
                .requestMatchers("/api/member/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/menus/by-role").authenticated()
                .requestMatchers("/api/settings/sms/fax", "/api/settings/sms/fax/**").hasRole("SUPER_ADMIN")
                .requestMatchers("/api/settings", "/api/settings/**").hasAnyRole("SUPER_ADMIN", "ORDERING")
                .requestMatchers("/api/menus", "/api/menus/**").hasAnyRole("SUPER_ADMIN", "ORDERING")
                .requestMatchers("/api/vendors", "/api/vendors/**").hasAnyRole("SUPER_ADMIN", "ORDERING")
                .requestMatchers(HttpMethod.GET, "/api/region-guides").hasAnyRole("SUPER_ADMIN", "ORDERING")
                .requestMatchers("/api/photos", "/api/photos/**").hasAnyRole("SUPER_ADMIN", "ORDERING")
                .requestMatchers("/api/base-products", "/api/base-products/**").hasRole("SUPER_ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/products/search").hasAnyRole("SUPER_ADMIN", "ORDERING")
                .requestMatchers(HttpMethod.GET, "/api/products/vendors").hasAnyRole("SUPER_ADMIN", "ORDERING")
                .requestMatchers(HttpMethod.GET, "/api/products/all").authenticated()
                .requestMatchers("/api/products", "/api/products/**").hasRole("SUPER_ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/messages/*/resend").hasAnyRole("SUPER_ADMIN", "ORDERING")
                .requestMatchers("/api/orders", "/api/orders/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/posts", "/api/posts/**").authenticated()
                .requestMatchers(HttpMethod.PATCH, "/api/posts/*/notice").hasRole("SUPER_ADMIN")
                .requestMatchers("/api/posts", "/api/posts/**").authenticated()
                .anyRequest().authenticated()
            )
            // 로그인이 없거나 만료·잘못된 토큰은 401, 로그인했지만 권한이 없으면 403 (#1177)
            // 프론트는 401 을 받으면 로그인 화면으로 보낸다.
            .exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
