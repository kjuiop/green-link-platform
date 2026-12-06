package com.greenlink.shopcore.application.customerauth.dto;

/**
 * 카카오 로그인 결과. 로그인됐으면 accessToken·member, 카카오가 휴대폰 번호를 주지 않은 신규 사용자면
 * phoneRequired=true 와 signupTicket(가입 대기표, 문자 인증 후 가입 완료에 쓴다).
 */
public record KakaoLoginResult(String accessToken, CustomerMember member, boolean phoneRequired, String signupTicket) {

    public static KakaoLoginResult signedIn(CustomerSession session) {
        return new KakaoLoginResult(session.accessToken(), session.member(), false, null);
    }

    public static KakaoLoginResult phoneRequired(String signupTicket) {
        return new KakaoLoginResult(null, null, true, signupTicket);
    }
}
