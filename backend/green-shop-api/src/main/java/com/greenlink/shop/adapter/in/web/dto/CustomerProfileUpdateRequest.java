package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.customerauth.dto.CustomerProfileUpdate;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CustomerProfileUpdateRequest(@NotBlank @Size(max = 50) String name, Boolean optionalAgreed,
                                           @Size(max = 10) String gender, @Size(max = 10) String ageRange,
                                           @Size(max = 4) String birthday, @Size(max = 4) String birthyear,
                                           Boolean marketingAgreed) {

    public CustomerProfileUpdate toCommand() {
        return new CustomerProfileUpdate(name, Boolean.TRUE.equals(optionalAgreed), gender, ageRange, birthday, birthyear,
            Boolean.TRUE.equals(marketingAgreed));
    }
}
