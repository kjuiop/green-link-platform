package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.Size;

/** password: 비밀번호가 있는 회원만(카카오 전용 회원은 비움) */
public record CustomerWithdrawRequest(@Size(max = 64) String password) {
}
