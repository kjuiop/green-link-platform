package com.greenlink.shopcore.application.customerauth.usecase;

import com.greenlink.shopcore.application.customerauth.dto.CustomerSession;

public interface CustomerKakaoAuthUseCase {
    /** 카카오 로그인 화면 주소. state 는 wreath 가 만든 CSRF 방지 값. */
    String authorizeUrl(String slug, String redirectUri, String state);

    /** 인가 코드로 로그인(처음이면 가입). redirectUri 는 인가 요청 때와 같은 값. */
    CustomerSession login(String slug, String code, String redirectUri, String clientKey);
}
