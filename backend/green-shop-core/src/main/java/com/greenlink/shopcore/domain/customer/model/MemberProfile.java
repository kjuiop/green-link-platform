package com.greenlink.shopcore.domain.customer.model;

/** 회원 선택 정보. gender 는 FEMALE/MALE, birthday 는 MMDD, birthyear 는 YYYY. 없으면 null. */
public record MemberProfile(String gender, String ageRange, String birthday, String birthyear) {
    public static final MemberProfile EMPTY = new MemberProfile(null, null, null, null);
}
