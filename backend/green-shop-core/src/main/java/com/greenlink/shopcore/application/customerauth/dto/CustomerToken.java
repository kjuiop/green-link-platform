package com.greenlink.shopcore.application.customerauth.dto;

import java.time.Instant;

/** 회원 토큰에서 읽은 값. issuedAt 은 발급 시각(초 단위) — 가입 전에 발급된 토큰(탈퇴 전 토큰)을 거르는 데 쓴다. */
public record CustomerToken(Long customerId, Long brandId, Instant issuedAt) {
}
