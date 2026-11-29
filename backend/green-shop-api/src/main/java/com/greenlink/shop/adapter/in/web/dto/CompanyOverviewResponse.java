package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.admin.dto.CompanyOverview;

import java.util.List;

public record CompanyOverviewResponse(Long companyId, String companyName, boolean onurimEnabled,
                                      int approvedCount, int pendingCount, int suspendedCount, int brandCount,
                                      List<CompanyOverview.PartnerAdmin> partnerAdmins) {

    public static CompanyOverviewResponse from(CompanyOverview c) {
        return new CompanyOverviewResponse(c.companyId(), c.companyName(), c.onurimEnabled(), c.approvedCount(),
            c.pendingCount(), c.suspendedCount(), c.brandCount(), c.partnerAdmins());
    }
}
