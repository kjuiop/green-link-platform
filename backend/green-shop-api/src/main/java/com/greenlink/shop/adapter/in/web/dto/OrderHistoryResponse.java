package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.audit.dto.OrderHistoryEntry;

import java.time.LocalDateTime;

/** 주문 상세 이력 한 줄(#1091) */
public record OrderHistoryResponse(LocalDateTime at, String action, String actionLabel, String actorName, String summary) {
    public static OrderHistoryResponse from(OrderHistoryEntry e) {
        return new OrderHistoryResponse(e.at(), e.action().name(), e.action().label(), e.actorName(), e.summary());
    }
}
