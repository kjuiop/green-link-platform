package com.greenlink.shopcore.application.salesetting.dto;

import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;

import java.util.List;

public record SaleSettingPage(List<BrandSaleSetting> items, long total, int page, int size) {}
