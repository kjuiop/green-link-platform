package com.greenlink.core.application.order.dto;

import java.util.List;

public record DuplicateCheckCommand(
        Long orderingCompanyId,
        String deliveryDate,
        String ordererPhone,
        String recipientName,
        String recipientPhone,
        String placeName,
        String address,
        List<Long> productIds,
        List<String> productNames,
        String ribbonRight
) {
}
