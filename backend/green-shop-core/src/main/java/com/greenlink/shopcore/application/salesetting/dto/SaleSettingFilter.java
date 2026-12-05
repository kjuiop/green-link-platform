package com.greenlink.shopcore.application.salesetting.dto;

public record SaleSettingFilter(Long vendorCompanyId, Status status, String keyword, int page, int size) {

    public enum Status { ALL, SELLABLE, UNSELLABLE, NO_SALE_PRICE, REVERSE_MARGIN, DISPLAYED }

    public static final int MAX_SIZE = 200;

    public SaleSettingFilter {
        status = status == null ? Status.ALL : status;
        page = Math.max(page, 0);
        size = size <= 0 ? 50 : Math.min(size, MAX_SIZE);
    }
}
