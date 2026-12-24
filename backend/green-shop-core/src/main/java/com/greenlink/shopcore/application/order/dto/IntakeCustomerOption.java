package com.greenlink.shopcore.application.order.dto;

import java.time.LocalDateTime;

/** 신규 주문 팝업 고객 검색 결과(#1081). segment·companyName: 거래처 정보(#1095) */
public record IntakeCustomerOption(Long id, String name, String phone, String type, LocalDateTime lastOrderAt,
                                   String segment, String companyName) {}
