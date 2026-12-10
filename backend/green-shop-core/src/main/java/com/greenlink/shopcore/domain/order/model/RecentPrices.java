package com.greenlink.shopcore.domain.order.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 고객의 상품별 최근 판매가(#1097, 명세 4.2). 참고값 — 단가를 자동으로 바꾸지 않는다.
 * 결제대기·만료·취소 주문은 빼고, 판매 상품은 saleSettingId, 자체 상품은 ownProductId(#1099), 직접 입력은 이름+규격으로
 * 묶어 가장 최근 단가 하나.
 */
public final class RecentPrices {

    private static final Set<ShopOrderStatus> SKIP_STATUS = Set.of(ShopOrderStatus.PAYMENT_PENDING, ShopOrderStatus.EXPIRED);

    public record Price(Long saleSettingId, Long ownProductId, String name, String spec, long unitPrice,
                        LocalDateTime orderedAt, String orderNo) {}

    private RecentPrices() {}

    public static List<Price> of(List<ShopOrder> orders) {
        List<ShopOrder> sorted = new ArrayList<>(orders);
        sorted.sort(Comparator.comparing(ShopOrder::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(ShopOrder::getId, Comparator.nullsLast(Comparator.reverseOrder())));
        Map<String, Price> latest = new LinkedHashMap<>();
        for (ShopOrder o : sorted) {
            if (SKIP_STATUS.contains(o.getStatus()) || o.getOrderStatus() == ShopCustomerOrderStatus.CANCELLED) {
                continue;
            }
            for (ShopOrderItem i : o.getItems()) {
                String name = i.getName() == null ? "" : i.getName().strip();
                String spec = i.getSpec() == null ? "" : i.getSpec().strip();
                String key = i.getSaleSettingId() != null ? "S:" + i.getSaleSettingId()
                    : i.getOwnProductId() != null ? "O:" + i.getOwnProductId()
                    : "D:" + name + "\u0000" + spec;
                latest.putIfAbsent(key, new Price(i.getSaleSettingId(), i.getOwnProductId(), name,
                    spec.isEmpty() ? null : spec,
                    i.getUnitPrice(), o.getCreatedAt(), o.getOrderNo()));
            }
        }
        return List.copyOf(latest.values());
    }
}
