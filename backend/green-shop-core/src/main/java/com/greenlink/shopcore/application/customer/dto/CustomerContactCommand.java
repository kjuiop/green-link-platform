package com.greenlink.shopcore.application.customer.dto;

/** 연락처 추가·수정 입력(#1142). 검증은 도메인이 한다 */
public record CustomerContactCommand(String name, String phone, String memo) {}
