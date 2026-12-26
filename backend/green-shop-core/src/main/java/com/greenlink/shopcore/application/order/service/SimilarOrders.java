package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.order.dto.DuplicateCandidate;
import com.greenlink.shopcore.domain.order.model.DuplicateOrderRule;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * 같은 브랜드·같은 배송일 주문 중 비슷한 주문(규칙은 {@link DuplicateOrderRule}). 접수 때 중복 의심(#1083)과
 * 발주 때 진행 중인 비슷한 발주 경고(#1109, T-012)가 같이 쓴다. 일치 항목 많은 순 → 배송 시각 가까운 순 최대 5건.
 */
final class SimilarOrders {

    static final int SAME_DAY_LIMIT = 300;
    static final int CANDIDATE_LIMIT = 5;

    record Hit(ShopOrder order, List<DuplicateOrderRule.Field> matched) {}

    private SimilarOrders() {}

    /** filter: 후보로 볼 주문(예: 자기 자신 제외, 진행 중 발주만) */
    static List<Hit> find(ShopOrderRepository repository, ShopOrder order, Predicate<ShopOrder> filter) {
        LocalDateTime day = order.getDetails().deliveryAt().toLocalDate().atStartOfDay();
        DuplicateOrderRule.Subject input = subject(order);
        return repository.findSameDayForDuplicate(order.getBrandId(), day, day.plusDays(1), SAME_DAY_LIMIT).stream()
            .filter(filter)
            .map(o -> new Hit(o, DuplicateOrderRule.match(input, subject(o))))
            .filter(h -> !h.matched().isEmpty())
            .sorted(Comparator.comparingInt((Hit h) -> -h.matched().size())
                .thenComparingLong(h -> Math.abs(Duration.between(
                    h.order().getDetails().deliveryAt(), order.getDetails().deliveryAt()).toMinutes())))
            .limit(CANDIDATE_LIMIT)
            .toList();
    }

    static DuplicateOrderRule.Subject subject(ShopOrder o) {
        var d = o.getDetails();
        // 장소 비교는 배송지 한 칸 기준(#1192) — 장소명만 있는 예전 주문과 주소 칸만 있는 새 주문도 같은 글자면 겹친다
        return new DuplicateOrderRule.Subject(d.ordererPhone(), d.receiverName(), d.receiverPhone(), d.deliveryPlace(),
            d.deliveryAddress(),
            o.getItems().stream().map(ShopOrderItem::getSaleSettingId).filter(Objects::nonNull).toList(),
            o.getItems().stream().map(ShopOrderItem::getName).toList(),
            d.ribbonRight());
    }

    static DuplicateCandidate candidate(Hit hit) {
        ShopOrder o = hit.order();
        var d = o.getDetails();
        List<ShopOrderItem> its = o.getItems();
        String summary = its.isEmpty() ? "" : its.get(0).getName() + (its.size() > 1 ? " 외 " + (its.size() - 1) + "건" : "");
        return new DuplicateCandidate(o.getId(), o.getOrderNo(), o.getIntake().channel().name(), d.ordererName(),
            d.ordererPhone(), d.receiverName(), d.receiverPhone(), d.placeName(), d.deliveryAddress(), d.deliveryAt(),
            d.ribbonRight(), summary, o.getTotalAmount(),
            hit.matched().stream().sorted().map(Enum::name).toList());
    }
}
