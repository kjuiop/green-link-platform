package com.greenlink.shop.adapter.in.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.regex.Pattern;

@Component
public class ClientIpResolver {

    private static final Pattern UUID = Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");

    private final byte[] proxySecret;

    public ClientIpResolver(@Value("${shop.proxy.secret:}") String proxySecret) {
        this.proxySecret = proxySecret.getBytes(StandardCharsets.UTF_8);
    }

    // 프록시(Vercel) 서버의 IP가 아니라 실제 사용자 IP를 쓰기 위해, 공유 시크릿이 맞을 때만 X-Shop-Client-Ip 를 신뢰한다.
    public String resolve(HttpServletRequest http) {
        String proxied = http.getHeader("X-Shop-Client-Ip");
        String secret = http.getHeader("X-Shop-Proxy-Secret");
        if (proxySecret.length > 0 && proxied != null && !proxied.isBlank() && secret != null
                && MessageDigest.isEqual(proxySecret, secret.getBytes(StandardCharsets.UTF_8))) {
            return proxied.trim();
        }
        String forwarded = http.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String[] hops = forwarded.split(",");
            return hops[hops.length - 1].trim();
        }
        return http.getRemoteAddr();
    }

    /**
     * AI 호출 한도용 사용자 키. 비로그인은 wreath 프록시가 발급·검증한 브라우저 쿠키 uuid 를 "session:{uuid}" 로 쓴다.
     * 프록시 시크릿이 맞고 UUID 형식일 때만 믿으며, 아니면 null(IP 한도만). 고객 로그인이 생기면 "member:{id}" 를 우선한다.
     */
    public String userKey(HttpServletRequest http) {
        String session = http.getHeader("X-Shop-Client-Session");
        if (!trustedProxy(http) || session == null) {
            return null;
        }
        String trimmed = session.trim();
        return UUID.matcher(trimmed).matches() ? "session:" + trimmed : null;
    }

    private boolean trustedProxy(HttpServletRequest http) {
        String secret = http.getHeader("X-Shop-Proxy-Secret");
        return proxySecret.length > 0 && secret != null
            && MessageDigest.isEqual(proxySecret, secret.getBytes(StandardCharsets.UTF_8));
    }
}
