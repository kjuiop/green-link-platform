package com.greenlink.admin.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InternalOnurimRejectRequest(@NotNull Long operatorId, @NotBlank @Size(max = 500) String reason) {}
