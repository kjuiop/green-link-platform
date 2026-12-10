package com.greenlink.shopcore.application.order.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.order.model.ShopOrder;

import java.util.List;

/** 직원 접수 주문을 온우림에 발주 확정(#1107). 권한은 브랜드 접근 + 메뉴 API 경로. */
public interface ShopOrderDispatchUseCase {

    /** 발주 창: 빠진 필수값 + 배송 지역에 배송 가능한 수주사와 그 수주사의 판매 가능한 온우림 상품. */
    DispatchOptions options(ManagementActor actor, Long brandId, Long orderId);

    /** 온우림에 발주하고 발주완료로 바뀐 주문을 돌려준다. 실패하면 주문은 미발주 그대로. */
    ShopOrder dispatch(ManagementActor actor, Long brandId, Long orderId, DispatchCommand command);

    /** lines: 주문 상품 줄마다(itemId) 보낼 온우림 상품(같은 브랜드 판매 설정 id). version: 화면이 읽은 주문 버전. */
    record DispatchCommand(Long version, Long vendorCompanyId, List<Line> lines) {
        public record Line(Long itemId, Long productSettingId) {}
    }

    record DispatchOptions(List<String> missing, List<Vendor> vendors) {
        public record Vendor(Long companyId, String name, List<Product> products) {}

        /** settingId = 판매 설정 id, onurimPrice = 발주가(상품가 + 수주사 수수료) */
        public record Product(Long settingId, Long onurimProductId, String name, String category, long onurimPrice) {}
    }
}
