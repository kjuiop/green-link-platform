package com.greenlink.core.application.shopservice.dto;

/**
 * 거절된 shop 주문을 다시 발주할 수 있는 수주업체. totalAmount 는 발주사가 내는 금액(상품 가격 + 수주사 수수료, 추가 비용·조정 포함),
 * difference = totalAmount − 지금 주문 금액.
 */
public record ShopVendorCandidate(Long companyId, String companyName, long totalAmount, long difference) {}
