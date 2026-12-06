package com.greenlink.shopcore.application.customerauth.dto;

/** 일반 회원가입 입력. 선택 정보는 optionalAgreed 일 때만 쓴다. */
public record CustomerSignupCommand(String loginId, String password, String name, String phone, String verificationToken,
                                    boolean age14Agreed, boolean termsAgreed, boolean privacyAgreed,
                                    boolean optionalAgreed, boolean marketingAgreed,
                                    String termsVersion, String privacyVersion,
                                    String gender, String ageRange, String birthday, String birthyear) {
}
