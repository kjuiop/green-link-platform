package com.greenlink.shopcore.domain.customer.model;

/** 주문자(보내는 분) 추천 한 줄(#1142). phone 은 숫자만 */
public record SenderSuggestion(String name, String phone, Source source) {

    public enum Source {
        /** 고객 대표번호(고객 전화번호, 회원은 가입 번호) */
        PRIMARY,
        /** 직원이 고객 상세에 등록한 연락처 */
        CONTACT,
        /** 이 고객 지난 주문의 주문자 */
        ORDER
    }
}
