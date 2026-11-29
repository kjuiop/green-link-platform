package com.greenlink.shopcore.application.admin.usecase;

import com.greenlink.shopcore.application.admin.dto.CompanyOverview;
import com.greenlink.shopcore.application.common.ManagementActor;

import java.util.List;

public interface CompanyOverviewUseCase {
    List<CompanyOverview> list(ManagementActor actor);
}
