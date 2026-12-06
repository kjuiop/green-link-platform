package com.greenlink.shopcore.application.customerauth.dto;

/**
 * 카카오 사용자 정보(동의한 항목만, 없으면 null). 값은 카카오 형식 그대로:
 * phone "+82 10-1234-5678", gender "female/male", ageRange "30~39", birthday "MMDD", birthyear "YYYY".
 */
public record KakaoUser(String id, String name, String phone, String gender, String ageRange, String birthday,
                        String birthyear) {
}
