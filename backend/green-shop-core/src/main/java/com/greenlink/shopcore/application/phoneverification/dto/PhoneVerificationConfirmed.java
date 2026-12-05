package com.greenlink.shopcore.application.phoneverification.dto;

/** 인증 성공: 가입 등에 함께 보낼 1회용 토큰 */
public record PhoneVerificationConfirmed(String verificationToken, long expiresInSeconds) {
}
