package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;

import java.time.LocalDateTime;

public record SaleSettingResponse(Long id, Long onurimProductId, Long vendorCompanyId, String vendorName,
                                  String name, String category, long onurimPrice, Long salePrice,
                                  boolean displayYn, boolean sellable, boolean onurimEnabled,
                                  boolean onurimDeleted, boolean vendorAvailable, boolean reverseMargin,
                                  boolean noSalePrice, LocalDateTime lastSyncedAt) {

    public static SaleSettingResponse from(BrandSaleSetting s) {
        return new SaleSettingResponse(s.getId(), s.getOnurimProductId(), s.getVendorCompanyId(), s.getVendorName(),
            s.getName(), s.getCategory(), s.getOnurimPrice(), s.getSalePrice(), s.isDisplayYn(), s.isSellable(),
            s.isOnurimEnabled(), s.isOnurimDeleted(), s.isVendorAvailable(), s.isReverseMargin(),
            s.getSalePrice() == null, s.getLastSyncedAt());
    }
}
