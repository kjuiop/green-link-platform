package com.greenlink.core.application.settlement.usecase;

import com.greenlink.core.application.settlement.dto.AdminSettlementQuery;
import com.greenlink.core.application.settlement.dto.SettlementOrderResult;

import java.util.List;

public interface GetSettingsSettlementDetailUseCase {
    List<SettlementOrderResult> getSettingsSettlementDetail(Long companyId, AdminSettlementQuery query);
}
