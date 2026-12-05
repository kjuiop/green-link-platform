package com.greenlink.admin.adapter.in.web.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateCompanyFeatureRequest(@NotNull Boolean enabled) {}
