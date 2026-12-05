package com.greenlink.shopcore.application.phoneverification.port;

/** 인증 문자 발송(온우림 내부 API). 실패하면 예외. */
public interface VerificationSmsSender {
    void send(String brandName, String phone, String code);
}
