package com.greenlink.admin.adapter.in.web.dto;

import com.greenlink.core.application.order.dto.PreviewOrderAmountCommand;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record PreviewOrderAmountRequest(
        Long orderId,
        @NotNull Long vendorId,
        @NotNull Long productId,
        @Min(1) int quantity,
        @Min(0) Long extraCost) {

    public PreviewOrderAmountCommand toCommand() {
        return new PreviewOrderAmountCommand(orderId, vendorId, productId, quantity, extraCost);
    }
}
