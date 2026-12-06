package com.greenlink.shopcore.application.customerauth.dto;

/**
 * 카카오 로그인 결과. 로그인됐으면 accessToken·member. 카카오가 이름이나 휴대폰 번호를 주지 않은 신규 사용자면
 * signupRequired=true, 없는 값(phoneRequired·nameRequired)과 signupTicket(가입 대기표, 없는 값을 받아 가입 완료에 쓴다).
 */
public record KakaoLoginResult(String accessToken, CustomerMember member, boolean signupRequired,
                               boolean phoneRequired, boolean nameRequired, String signupTicket) {

    public static KakaoLoginResult signedIn(CustomerSession session) {
        return new KakaoLoginResult(session.accessToken(), session.member(), false, false, false, null);
    }

    public static KakaoLoginResult signupRequired(boolean phoneRequired, boolean nameRequired, String signupTicket) {
        return new KakaoLoginResult(null, null, true, phoneRequired, nameRequired, signupTicket);
    }
}
