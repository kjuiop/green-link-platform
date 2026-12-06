package com.greenlink.shopcore.application.customerauth.usecase;

import com.greenlink.shopcore.application.customerauth.dto.CustomerSession;
import com.greenlink.shopcore.application.customerauth.dto.KakaoLoginResult;

public interface CustomerKakaoAuthUseCase {
    /** 카카오 로그인 화면 주소. state 는 wreath 가 만든 CSRF 방지 값. */
    String authorizeUrl(String slug, String redirectUri, String state);

    /**
     * 인가 코드로 로그인(처음이면 가입). redirectUri 는 인가 요청 때와 같은 값.
     * 이미 이 카카오로 가입한 회원은 번호 없이 로그인, 신규인데 카카오가 번호를 주지 않으면 가입 대기표를 준다.
     */
    KakaoLoginResult login(String slug, String code, String redirectUri, String clientKey);

    /** 가입 대기표 + 문자 인증한 번호로 카카오 가입을 마친다 */
    CustomerSession completeSignup(String slug, String signupTicket, String name, String phone, String verificationToken,
                                   String clientKey);
}
