package com.greenlink.shopcore.domain.customer.model;

import java.util.List;

public record ShopCustomerPage(List<ShopCustomer> items, long total, int page, int size) {}
