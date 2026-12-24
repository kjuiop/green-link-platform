package com.greenlink.admin.adapter.in.web.dto;

import com.greenlink.core.application.order.dto.DuplicateCheckCommand;
import jakarta.validation.constraints.Size;

import java.util.List;

public record DuplicateCheckRequest(
        Long orderingCompanyId,
        @Size(max = 20) String deliveryDate,
        @Size(max = 30) String ordererPhone,
        @Size(max = 100) String recipientName,
        @Size(max = 30) String recipientPhone,
        @Size(max = 200) String placeName,
        @Size(max = 300) String address,
        @Size(max = 20) List<Long> productIds,
        @Size(max = 20) List<@Size(max = 100) String> productNames,
        @Size(max = 200) String ribbonRight
) {
    public DuplicateCheckCommand toCommand(Long orderingCompanyId) {
        return new DuplicateCheckCommand(orderingCompanyId, deliveryDate, ordererPhone, recipientName, recipientPhone,
                placeName, address, productIds, productNames, ribbonRight);
    }
}
