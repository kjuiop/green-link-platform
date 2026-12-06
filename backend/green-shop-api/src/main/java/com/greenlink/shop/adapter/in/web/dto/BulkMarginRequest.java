package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.salesetting.dto.BulkMarginCommand;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record BulkMarginRequest(Long vendorCompanyId,
                                @Size(max = 2000) List<Long> saleSettingIds,
                                @NotNull BulkMarginCommand.Mode mode,
                                @NotNull BigDecimal value,
                                boolean overwriteExisting) {

    public BulkMarginCommand toCommand() {
        return new BulkMarginCommand(vendorCompanyId, saleSettingIds, mode, value, overwriteExisting);
    }
}
