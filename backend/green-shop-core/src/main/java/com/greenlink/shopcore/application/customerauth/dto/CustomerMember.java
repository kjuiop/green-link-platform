package com.greenlink.shopcore.application.customerauth.dto;

import com.greenlink.shopcore.domain.customer.model.MemberAccount;
import com.greenlink.shopcore.domain.customer.model.MemberProfile;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;

import java.time.LocalDateTime;

/** 고객 화면에 내려주는 회원 정보(본인). phone 은 숫자만. hasPassword=false 면 카카오로만 가입(비밀번호 변경 없음). */
public record CustomerMember(Long id, String loginId, String name, String phone, String gender, String ageRange,
                             String birthday, String birthyear, boolean marketingAgreed, boolean hasPassword,
                             boolean optionalAgreed, LocalDateTime marketingAgreedAt) {

    public static CustomerMember from(ShopCustomer c) {
        MemberAccount account = c.getAccount();
        MemberProfile profile = account == null ? MemberProfile.EMPTY : account.getProfile();
        var consent = account == null ? null : account.getConsent();
        return new CustomerMember(c.getId(), account == null ? null : account.getLoginId(), c.getName(), c.getPhone(),
            profile.gender(), profile.ageRange(), profile.birthday(), profile.birthyear(),
            consent != null && consent.marketingAgreed(), account != null && account.hasPassword(),
            consent != null && consent.optionalAgreedAt() != null, consent == null ? null : consent.marketingAgreedAt());
    }
}
