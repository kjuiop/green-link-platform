package com.greenlink.core.application.shopservice.usecase;

/**
 * shop 고객 휴대폰 인증 문자 발송. 인증번호 생성·검증은 shop 이 하고 온우림은 정해진 문구로 보내기만 한다
 * (자유 문구를 받지 않아 내부 시크릿이 새도 임의 문자 발송 통로가 되지 않는다).
 */
public interface SendShopVerificationSmsUseCase {
    void sendShopVerification(String brandName, String phone, String code);
}
