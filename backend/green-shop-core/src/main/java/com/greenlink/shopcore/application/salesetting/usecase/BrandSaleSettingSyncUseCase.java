package com.greenlink.shopcore.application.salesetting.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.salesetting.dto.SyncResult;
import com.greenlink.shopcore.application.salesetting.dto.SyncSummary;

public interface BrandSaleSettingSyncUseCase {
    SyncSummary syncAll();
    SyncResult syncBrand(ManagementActor actor, Long brandId);
}
