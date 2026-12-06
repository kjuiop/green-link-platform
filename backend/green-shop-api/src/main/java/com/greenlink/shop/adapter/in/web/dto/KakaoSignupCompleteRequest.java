package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 카카오 가입 마치기: 가입 대기표 + 문자 인증한 휴대폰 번호 */
public record KakaoSignupCompleteRequest(@NotBlank @Size(max = 2000) String signupTicket,
                                         @NotBlank @Size(max = 20) String phone,
                                         @NotBlank @Size(max = 200) String verificationToken) {
}
