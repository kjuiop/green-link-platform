package com.greenlink.core.application.order.dto;

public record PreviewOrderAmountCommand(Long orderId, Long vendorId, Long productId, int quantity, Long extraCost) {}
