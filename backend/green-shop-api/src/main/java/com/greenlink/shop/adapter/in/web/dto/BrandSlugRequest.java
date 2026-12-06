package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BrandSlugRequest(@NotBlank @Size(max = 50) String slug) {}
