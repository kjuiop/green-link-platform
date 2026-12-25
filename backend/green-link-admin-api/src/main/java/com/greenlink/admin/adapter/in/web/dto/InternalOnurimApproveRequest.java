package com.greenlink.admin.adapter.in.web.dto;

import com.greenlink.core.domain.company.model.CompanyType;
import jakarta.validation.constraints.NotNull;

public record InternalOnurimApproveRequest(@NotNull Long operatorId, @NotNull CompanyType type) {}
