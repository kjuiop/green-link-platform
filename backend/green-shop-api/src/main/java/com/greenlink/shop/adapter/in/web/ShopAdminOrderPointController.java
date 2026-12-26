package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.point.dto.OrderPointView;
import com.greenlink.shopcore.application.point.usecase.ShopPointRateUseCase;
import com.greenlink.shopcore.domain.point.model.OrderPointPlan;
import com.greenlink.shopcore.domain.point.model.PointRate;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/** 주문 예상 포인트(#1207) — 주문 관리 메뉴 권한(/api/brands/*&#47;orders/**) */
@RestController
@RequestMapping("/api/brands/{brandId}/orders")
public class ShopAdminOrderPointController {

    private final ShopPointRateUseCase pointRates;

    public ShopAdminOrderPointController(ShopPointRateUseCase pointRates) {
        this.pointRates = pointRates;
    }

    public record PreviewRequest(Long customerId, Long orderId, Long adjustmentAmount,
                                 @Size(max = 100) List<ShopPointRateUseCase.PreviewLine> lines) {}

    /** rate: 적용률 %, source: PRODUCT·EXCLUDED·CUSTOMER·NONE(고객률 미설정) */
    public record PlanResponse(long expectedPoints, Long customerId, List<Line> lines) {
        public record Line(String name, long lineAmount, long baseAmount, BigDecimal rate, String source, long points) {}

        static PlanResponse from(OrderPointPlan p) {
            return new PlanResponse(p.expectedPoints(), p.customerId(), p.lines().stream()
                .map(l -> new Line(l.name(), l.lineAmount(), l.baseAmount(), PointRate.toPercent(l.rateBp()),
                    l.source().name(), l.points()))
                .toList());
        }
    }

    /** earned: 지금까지 적립된 순합계, eligible=false: 적립 대상 아님(고객 없음·AI flower) */
    public record OrderPointResponse(PlanResponse plan, long earned, boolean eligible, boolean customerRateSet) {
        static OrderPointResponse from(OrderPointView v) {
            return new OrderPointResponse(PlanResponse.from(v.plan()), v.earned(), v.eligible(), v.customerRateSet());
        }
    }

    @GetMapping("/{orderId}/points")
    public OrderPointResponse points(@PathVariable Long brandId, @PathVariable Long orderId,
                                     @AuthenticationPrincipal ShopPrincipal principal) {
        return OrderPointResponse.from(pointRates.orderPoints(principal.toActor(), brandId, orderId));
    }

    @PostMapping("/points-preview")
    public PlanResponse preview(@PathVariable Long brandId, @Valid @RequestBody PreviewRequest request,
                                @AuthenticationPrincipal ShopPrincipal principal) {
        return PlanResponse.from(pointRates.preview(principal.toActor(), brandId, request.customerId(),
            request.lines() == null ? List.of() : request.lines(),
            request.adjustmentAmount() == null ? 0 : request.adjustmentAmount(), request.orderId()));
    }
}
