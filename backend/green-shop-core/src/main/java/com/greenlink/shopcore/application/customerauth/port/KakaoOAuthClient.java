package com.greenlink.shopcore.application.customerauth.port;

import com.greenlink.shopcore.application.customerauth.dto.KakaoUser;

/** 카카오 로그인(OAuth 인가 코드). 실패하면 예외. */
public interface KakaoOAuthClient {
    String authorizeUrl(String clientId, String redirectUri, String state);

    /** 인가 코드 → 카카오 액세스 토큰(사용자 정보 조회에만 쓰고 저장하지 않는다) */
    String exchangeToken(String clientId, String clientSecret, String redirectUri, String code);

    KakaoUser fetchUser(String accessToken);
}
