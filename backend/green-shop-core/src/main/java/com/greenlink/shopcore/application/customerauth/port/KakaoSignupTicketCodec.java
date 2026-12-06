package com.greenlink.shopcore.application.customerauth.port;

import com.greenlink.shopcore.application.customerauth.dto.KakaoUser;

import java.util.Optional;

/**
 * 카카오 가입 대기표. 카카오가 휴대폰 번호를 주지 않았을 때 카카오 사용자 정보를 서명해 잠시(10분) 맡겨 두고,
 * 문자 인증이 끝나면 그 값으로 가입한다. 화면이 내용을 바꿀 수 없고, 회원·관리자 토큰으로 쓰이지 않는다.
 */
public interface KakaoSignupTicketCodec {

    String issueTicket(Long brandId, KakaoUser user);

    /** 서명·만료·용도가 맞으면 값, 아니면 empty */
    Optional<KakaoSignupTicket> parseTicket(String ticket);

    record KakaoSignupTicket(Long brandId, KakaoUser user) {
    }
}
