package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotNull;

public record OwnProductActiveRequest(@NotNull Boolean active) {}
