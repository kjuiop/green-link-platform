package com.greenlink.shopcore.domain.order.model;

import java.util.List;

public record ShopOrderPage(List<ShopOrder> items, long total, int page, int size) {}
