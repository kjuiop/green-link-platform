package com.greenlink.shopcore.application.customer.dto;

import com.greenlink.shopcore.domain.customer.model.CustomerOrderStats;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;

public record CustomerSummary(ShopCustomer customer, CustomerOrderStats stats) {}
