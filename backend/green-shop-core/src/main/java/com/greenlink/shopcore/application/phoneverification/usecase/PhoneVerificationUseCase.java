package com.greenlink.shopcore.application.phoneverification.usecase;

import com.greenlink.shopcore.application.phoneverification.dto.PhoneVerificationConfirmed;

public interface PhoneVerificationUseCase {
    /** 인증번호 문자 발송. clientKey 는 IP·브라우저 단위 발송 한도용. */
    void send(String slug, String phone, String clientKey);

    PhoneVerificationConfirmed confirm(String slug, String phone, String code, String clientKey);

    /**
     * 인증 토큰을 확인하고 소진한다(가입 등에서 호출). 쓸 수 없으면 PHONE_VERIFICATION_REQUIRED.
     * phone 은 숫자만.
     */
    void consume(Long brandId, String phone, String verificationToken);
}
