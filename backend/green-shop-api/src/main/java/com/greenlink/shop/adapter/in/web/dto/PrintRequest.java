package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.print.dto.PrintRequestCommand;
import com.greenlink.shopcore.domain.print.model.PrintDocType;
import jakarta.validation.constraints.NotNull;

/** 문구를 보내지 않으면(null) 주문의 문구로 출력한다. 빠진 boolean 은 false(Jackson 3 은 원시형 null 을 거절) */
public record PrintRequest(@NotNull PrintDocType docType, Boolean showAmount, String ribbonLeft, String ribbonRight,
                           String cardMessage, Boolean applyToOrder, Long expectedVersion, String reprintReason) {

    public PrintRequestCommand toCommand() {
        return new PrintRequestCommand(docType, Boolean.TRUE.equals(showAmount), ribbonLeft, ribbonRight, cardMessage,
            Boolean.TRUE.equals(applyToOrder),
            expectedVersion, reprintReason);
    }
}
