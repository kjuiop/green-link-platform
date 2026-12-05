package com.greenlink.shopcore.domain.salesetting.model;

/** 온우림 카탈로그에서 읽어온 상품 한 건의 상태. price는 상품가 + 수주사 수수료다. */
public record OnurimProductSnapshot(Long productId, Long vendorCompanyId, String vendorName, String name,
                                    String category, int sortOrder, String memo, long price,
                                    boolean enabled, boolean deleted, boolean vendorAvailable) {}
