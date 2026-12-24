package com.greenlink.shopcore.application.print.dto;

import com.greenlink.shopcore.domain.print.model.PrintDocType;

/**
 * 출력 요청(#1125). 문구가 null 이면 주문의 값을 쓴다. applyToOrder 면 문구를 원본 주문에도 저장(T-027) —
 * expectedVersion 이 주문 버전과 같아야 한다.
 */
public record PrintRequestCommand(PrintDocType docType, boolean showAmount, String ribbonLeft, String ribbonRight,
                                  String cardMessage, boolean applyToOrder, Long expectedVersion, String reprintReason) {}
