package com.greenlink.shopcore.application.point.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.point.dto.OrderPointView;
import com.greenlink.shopcore.domain.point.model.OrderPointPlan;
import com.greenlink.shopcore.domain.point.model.ProductPointPolicy;
import com.greenlink.shopcore.domain.point.model.ProductPointSetting;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** 고객·상품 적립률과 주문 예상 포인트(#1207) */
public interface ShopPointRateUseCase {

    /** percent null = 미설정 */
    void setCustomerRate(ManagementActor actor, Long brandId, Long customerId, BigDecimal percent);

    ProductPointSetting setProductPolicy(ManagementActor actor, Long brandId, Long productId, ProductPointPolicy policy,
                                         BigDecimal percent);

    /** 브랜드 기본 적립률(#1213) — 고객률 미설정 고객에 쓴다. null = 미설정(0%) */
    Integer brandRate(ManagementActor actor, Long brandId);

    void setBrandRate(ManagementActor actor, Long brandId, BigDecimal percent);

    /** 목록용(권한은 목록을 연 쪽에서 확인) — 설정한 고객만 */
    Map<Long, Integer> customerRates(Long brandId, Collection<Long> customerIds);

    Map<Long, Long> balances(Collection<Long> customerIds);

    /** 설정이 없으면 결과에 없다(= 고객률 사용) */
    Map<Long, ProductPointSetting> productSettings(Long brandId, Collection<Long> productIds);

    OrderPointView orderPoints(ManagementActor actor, Long brandId, Long orderId);

    /** 신규주문·주문수정 화면의 예상 포인트(저장하지 않는다) */
    OrderPointPlan preview(ManagementActor actor, Long brandId, Long customerId, List<PreviewLine> lines,
                           long adjustmentAmount, Long orderId);

    /** ownProductId/saleSettingId 가 없으면 직접 입력 줄 */
    record PreviewLine(Long ownProductId, Long saleSettingId, String name, String spec, long lineAmount) {}
}
