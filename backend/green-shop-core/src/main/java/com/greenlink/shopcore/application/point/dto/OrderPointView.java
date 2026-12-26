package com.greenlink.shopcore.application.point.dto;

import com.greenlink.shopcore.domain.point.model.OrderPointPlan;

/**
 * 주문 포인트(#1207) — 예상(저장 때 스냅샷), 지금까지 적립된 순합계, 고객 기본률 설정 여부.
 * eligible=false 면 적립 대상 아님(고객 없음·AI flower — AI flower 는 배송완료 5%).
 */
public record OrderPointView(OrderPointPlan plan, long earned, boolean eligible, boolean customerRateSet) {}
