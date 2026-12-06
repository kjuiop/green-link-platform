package com.greenlink.core.application.vendor.dto;

import java.util.List;

public record VendorResult(
    Long id,
    Long companyId,
    String companyName,
    String businessNo,
    String faxNumber,
    String companyPhone,
    String managerName,
    String phone,
    String email,
    String address,
    String detailAddress,
    String loginId,
    String status,
    String createdAt,
    String companyType,
    List<RegionDto> regions,
    List<String> capabilities,
    String businessRegUrl,
    String bankBookUrl,
    String bankName,
    String accountNumber,
    String accountHolder,
    String businessStatus
) {
    public record RegionDto(String sido, String sigungu) {}
}
