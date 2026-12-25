package com.greenlink.shopcore.application.onurim.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 슈퍼관리자가 보는 온우림 이용 신청 한 건(#1157) — 온우림 관리자 화면과 같은 항목. */
public record OnurimApplicationDetail(
    Long id,
    Long companyId,
    String companyName,
    String applicantName,
    OnurimCompanyType desiredType,
    OnurimApplicationStatus status,
    String companyPhone,
    String address,
    String detailAddress,
    String taxInvoiceEmail,
    String memo,
    String faxNumber,
    String bankName,
    String accountNumber,
    String accountHolder,
    List<OnurimRegion> regions,
    String businessRegUrl,
    String bankBookUrl,
    OnurimCompanyType approvedType,
    String rejectReason,
    LocalDateTime processedAt,
    LocalDateTime createdAt
) {}
