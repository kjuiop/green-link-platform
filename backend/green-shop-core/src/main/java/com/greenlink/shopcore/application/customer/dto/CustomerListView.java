package com.greenlink.shopcore.application.customer.dto;

import java.util.List;

public record CustomerListView(List<CustomerSummary> items, long total, int page, int size) {}
