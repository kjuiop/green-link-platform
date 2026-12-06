package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.customerauth.dto.CustomerSignupCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 형식 검증(아이디·비밀번호 규칙·동의 등)은 서비스가 한다. 여기서는 길이 상한만. */
public record CustomerSignupRequest(@NotBlank @Size(max = 20) String loginId,
                                    @NotBlank @Size(max = 64) String password,
                                    @NotBlank @Size(max = 50) String name,
                                    @NotBlank @Size(max = 20) String phone,
                                    @NotBlank @Size(max = 100) String verificationToken,
                                    Boolean age14Agreed, Boolean termsAgreed, Boolean privacyAgreed,
                                    Boolean optionalAgreed, Boolean marketingAgreed,
                                    @NotBlank @Size(max = 20) String termsVersion,
                                    @NotBlank @Size(max = 20) String privacyVersion,
                                    @Size(max = 10) String gender, @Size(max = 10) String ageRange,
                                    @Size(max = 4) String birthday, @Size(max = 4) String birthyear) {

    public CustomerSignupCommand toCommand() {
        // 보내지 않은 동의는 동의하지 않은 것으로
        return new CustomerSignupCommand(loginId, password, name, phone, verificationToken, isTrue(age14Agreed),
            isTrue(termsAgreed), isTrue(privacyAgreed), isTrue(optionalAgreed), isTrue(marketingAgreed),
            termsVersion, privacyVersion, gender, ageRange, birthday, birthyear);
    }

    private static boolean isTrue(Boolean value) {
        return Boolean.TRUE.equals(value);
    }
}
