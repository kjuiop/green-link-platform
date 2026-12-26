package com.greenlink.shopcore.domain.point.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * 예상 포인트 계산(#1207). 순수 계산 — 저장소를 모른다.
 * <ol>
 *   <li>적립 대상 금액: 줄 금액에서 주문 할인(음수 조정 금액)을 줄 금액 비율로 나눠 뺀다(추가금은 대상 아님)</li>
 *   <li>적용률: 자체 상품의 상품 적립률·적립 제외 → 고객 기본 적립률 → 브랜드 기본 적립률(#1213) → 미설정이면 0%(NONE)</li>
 *   <li>포인트: 대상 금액 × 적용률, 줄마다 소수점 버림 후 합계</li>
 * </ol>
 * 고객이 없으면 모두 0%. 이미 적립된 주문을 고칠 때는 kept 의 같은 줄 적용률을 그대로 써서 적립률 변경이 소급되지 않게 한다.
 */
public final class OrderPointPlanner {

    private OrderPointPlanner() {}

    /** 계산에 쓰는 주문 줄. ownProductId 가 있으면 그 상품 적립정책을 본다 */
    public record Item(String key, String name, Long ownProductId, long lineAmount) {}

    public static OrderPointPlan plan(Long orderId, Long brandId, Long customerId, List<Item> items,
                                      long adjustmentAmount, Integer customerRateBp,
                                      Map<Long, ProductPointSetting> products, Map<String, OrderPointPlan.Line> kept) {
        return plan(orderId, brandId, customerId, items, adjustmentAmount, customerRateBp, null, products, kept);
    }

    public static OrderPointPlan plan(Long orderId, Long brandId, Long customerId, List<Item> items,
                                      long adjustmentAmount, Integer customerRateBp, Integer brandRateBp,
                                      Map<Long, ProductPointSetting> products, Map<String, OrderPointPlan.Line> kept) {
        String signature = signature(customerId, items, adjustmentAmount);
        long[] bases = bases(items, adjustmentAmount);
        List<OrderPointPlan.Line> lines = new ArrayList<>(items.size());
        long total = 0;
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            int bp;
            PointRateSource source;
            OrderPointPlan.Line keep = kept == null ? null : kept.get(it.key());
            if (customerId == null) {
                bp = 0;
                source = PointRateSource.NONE;
            } else if (keep != null) {
                bp = keep.rateBp();
                source = keep.source();
            } else {
                ProductPointSetting ps = it.ownProductId() == null ? null : products.get(it.ownProductId());
                if (ps != null && ps.policy() == ProductPointPolicy.PRODUCT_RATE) {
                    bp = ps.rateBp();
                    source = PointRateSource.PRODUCT;
                } else if (ps != null && ps.policy() == ProductPointPolicy.EXCLUDED) {
                    bp = 0;
                    source = PointRateSource.EXCLUDED;
                } else if (customerRateBp != null) {
                    bp = customerRateBp;
                    source = PointRateSource.CUSTOMER;
                } else if (brandRateBp != null) {
                    bp = brandRateBp;
                    source = PointRateSource.BRAND;
                } else {
                    bp = 0;
                    source = PointRateSource.NONE;
                }
            }
            long points = PointRate.points(bases[i], bp);
            total += points;
            lines.add(new OrderPointPlan.Line(it.key(), it.name(), it.lineAmount(), bases[i], bp, source, points));
        }
        return new OrderPointPlan(orderId, brandId, customerId, List.copyOf(lines), total, signature);
    }

    /** 줄별 대상 금액: 할인을 줄 금액 비율로 나누고(버림) 남는 원은 큰 줄부터 1원씩 */
    static long[] bases(List<Item> items, long adjustmentAmount) {
        long[] bases = new long[items.size()];
        long sum = 0;
        for (int i = 0; i < items.size(); i++) {
            bases[i] = Math.max(0, items.get(i).lineAmount());
            sum += bases[i];
        }
        long discount = Math.min(Math.max(0, -adjustmentAmount), sum);
        if (discount == 0 || sum == 0) {
            return bases;
        }
        long allocated = 0;
        long[] shares = new long[bases.length];
        for (int i = 0; i < bases.length; i++) {
            shares[i] = Math.floorDiv(discount * bases[i], sum);
            allocated += shares[i];
        }
        long left = discount - allocated;
        Integer[] order = new Integer[bases.length];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
        }
        java.util.Arrays.sort(order, (a, b) -> Long.compare(bases[b] - shares[b], bases[a] - shares[a]));
        for (int k = 0; left > 0; k = (k + 1) % order.length) {
            int i = order[k];
            if (bases[i] - shares[i] > 0) {
                shares[i]++;
                left--;
            }
        }
        for (int i = 0; i < bases.length; i++) {
            bases[i] -= shares[i];
        }
        return bases;
    }

    /** 같은 상품이 두 줄이면 두 번째부터 #2, #3 을 붙여 줄을 구분한다 */
    public static List<String> keys(List<String> rawKeys) {
        Map<String, Integer> seen = new HashMap<>();
        List<String> out = new ArrayList<>(rawKeys.size());
        for (String k : rawKeys) {
            int n = seen.merge(k, 1, Integer::sum);
            out.add(n == 1 ? k : k + "#" + n);
        }
        return out;
    }

    static String signature(Long customerId, List<Item> items, long adjustmentAmount) {
        StringBuilder sb = new StringBuilder().append(customerId).append('|').append(adjustmentAmount);
        items.forEach(i -> sb.append('|').append(i.key()).append('=').append(i.lineAmount()));
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(h);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * 지금 있어야 할 적립(#1207).
     * <ul>
     *   <li>대상 아님(고객 없음·AI flower·취소·매출 0)이면 0</li>
     *   <li>전액 입금(배분 ≥ 매출)이면 예상 포인트 전부</li>
     *   <li>아직 적립 전이면(부분 입금) 0</li>
     *   <li>적립 뒤 일부 해제·금액 증가로 미수가 생기면 입금 비율만큼(버림) — 차액 조정</li>
     * </ul>
     */
    public static long target(long expected, boolean eligible, long sale, long allocated, boolean holding) {
        if (!eligible || expected <= 0 || sale <= 0) {
            return 0;
        }
        if (allocated >= sale) {
            return expected;
        }
        if (!holding || allocated <= 0) {
            return 0;
        }
        return Math.floorDiv(expected * allocated, sale);
    }
}
