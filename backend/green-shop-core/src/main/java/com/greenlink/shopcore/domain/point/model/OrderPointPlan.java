package com.greenlink.shopcore.domain.point.model;

import java.util.List;

/**
 * 주문 저장 때의 예상 포인트(#1207) — 줄별 적용률·대상 금액·예상 포인트 스냅샷. 적립은 전액 입금 때 이 합계로.
 * signature: 다시 계산할지 판단하는 값(고객·줄·조정 금액) — 같으면 저장해 둔 스냅샷을 그대로 쓴다(진행 상태만 바뀐 저장 등).
 */
public record OrderPointPlan(Long orderId, Long brandId, Long customerId, List<Line> lines, long expectedPoints,
                             String signature) {

    /** key: 같은 줄을 알아보는 값(판매 설정·자체 상품·이름·규격), rateBp: 적용 만분율(NONE 이면 0) */
    public record Line(String key, String name, long lineAmount, long baseAmount, int rateBp, PointRateSource source,
                       long points) {}

    public static OrderPointPlan empty(Long orderId, Long brandId, String signature) {
        return new OrderPointPlan(orderId, brandId, null, List.of(), 0, signature);
    }
}
