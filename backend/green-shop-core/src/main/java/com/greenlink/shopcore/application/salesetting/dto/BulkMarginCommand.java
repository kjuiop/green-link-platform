package com.greenlink.shopcore.application.salesetting.dto;

import java.math.BigDecimal;
import java.util.List;

/** 대상은 vendorCompanyId 또는 saleSettingIds 중 정확히 하나만 지정한다. */
public record BulkMarginCommand(Long vendorCompanyId, List<Long> saleSettingIds, Mode mode,
                                BigDecimal value, boolean overwriteExisting) {

    public enum Mode { PERCENT, FIXED }
}
