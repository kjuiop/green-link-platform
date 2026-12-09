package com.greenlink.shopcore.application.order.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 비슷한 주문 후보(#1083). matched 는 DuplicateOrderRule.Field 이름(RECIPIENT·ORDERER_PHONE·PLACE·PRODUCT·RIBBON).
 * 같은 브랜드 관리자만 받는 값 — 주문 상세에 보이는 정도만 담는다.
 */
public record DuplicateCandidate(Long orderId, String orderNo, String channel, String ordererName, String ordererPhone,
                                 String receiverName, String receiverPhone, String placeName, String deliveryAddress,
                                 LocalDateTime deliveryAt, String ribbonRight, String itemSummary, long totalAmount,
                                 List<String> matched) {}
