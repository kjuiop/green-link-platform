package com.greenlink.shopcore.application.order.dto;

import java.time.LocalDateTime;

/** 신규 주문 팝업 고객 검색 결과(#1081) */
public record IntakeCustomerOption(Long id, String name, String phone, String type, LocalDateTime lastOrderAt) {}
