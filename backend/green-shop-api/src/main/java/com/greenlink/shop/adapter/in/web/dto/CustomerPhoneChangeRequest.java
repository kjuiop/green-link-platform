package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 휴대폰 번호 변경. password: 비밀번호가 있는 회원만(카카오 전용 회원은 비움) */
public record CustomerPhoneChangeRequest(@NotBlank @Size(max = 20) String phone,
                                         @NotBlank @Size(max = 200) String verificationToken,
                                         @Size(max = 64) String password) {
}
