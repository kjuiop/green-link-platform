package com.greenlink.shopcore.application.salesetting.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.salesetting.dto.BulkMarginCommand;
import com.greenlink.shopcore.application.salesetting.dto.BulkMarginPreview;
import com.greenlink.shopcore.application.salesetting.dto.SaleSettingFilter;
import com.greenlink.shopcore.application.salesetting.dto.SaleSettingPage;
import com.greenlink.shopcore.application.salesetting.dto.VendorOption;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;

import java.util.List;

public interface BrandSaleSettingManagementUseCase {
    SaleSettingPage list(ManagementActor actor, Long brandId, SaleSettingFilter filter);
    List<VendorOption> listVendors(ManagementActor actor, Long brandId);
    BrandSaleSetting updateSale(ManagementActor actor, Long brandId, Long saleSettingId, Long salePrice, boolean displayYn);
    BulkMarginPreview previewBulkMargin(ManagementActor actor, Long brandId, BulkMarginCommand command);
    int applyBulkMargin(ManagementActor actor, Long brandId, BulkMarginCommand command);
}
