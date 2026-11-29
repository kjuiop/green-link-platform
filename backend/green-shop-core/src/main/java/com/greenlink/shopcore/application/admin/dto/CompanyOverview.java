package com.greenlink.shopcore.application.admin.dto;

import java.util.List;

public record CompanyOverview(Long companyId, String companyName, boolean onurimEnabled,
                              int approvedCount, int pendingCount, int suspendedCount, int brandCount,
                              List<PartnerAdmin> partnerAdmins) {

    public record PartnerAdmin(String name, String loginId) {}
}
