package com.greenlink.shopcore.application.deposit.dto;

/** 배분 요청 한 줄 */
public record AllocationLine(Long orderId, long amount) {}
