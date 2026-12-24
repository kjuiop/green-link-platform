package com.greenlink.shopcore.domain.ownproduct.model;

import java.util.List;

public record OwnProductPage(List<OwnProduct> items, long total, int page, int size) {}
