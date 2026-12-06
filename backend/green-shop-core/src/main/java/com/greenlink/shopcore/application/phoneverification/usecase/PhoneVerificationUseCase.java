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

    /**
     * 소진하지 않고 쓸 수 있는 토큰인지만 확인한다. 쓸 수 없으면 PHONE_VERIFICATION_REQUIRED.
     * 가입 여부처럼 본인만 알아야 하는 응답 전에 부른다(실제 사용은 consume).
     */
    void requireValid(Long brandId, String phone, String verificationToken);
}
