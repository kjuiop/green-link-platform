package com.greenlink.shopcore.application.customerauth.dto;

/** 내 정보 수정. optionalAgreed 가 false 면 선택 정보 동의 철회(값 삭제), marketingAgreed 는 광고 수신 동의 여부. */
public record CustomerProfileUpdate(String name, boolean optionalAgreed, String gender, String ageRange, String birthday,
                                    String birthyear, boolean marketingAgreed) {
}
