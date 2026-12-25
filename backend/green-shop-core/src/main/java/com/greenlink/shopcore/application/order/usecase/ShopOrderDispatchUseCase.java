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

    /**
     * lines: 주문 상품 줄마다(itemId) 보낼 온우림 상품(같은 브랜드 판매 설정 id). version: 화면이 읽은 주문 버전.
     * similarAcknowledged: 진행 중인 비슷한 발주(중복 제작 위험, T-012)를 확인했다.
     */
    record DispatchCommand(Long version, Long vendorCompanyId, List<Line> lines, boolean similarAcknowledged) {
        public DispatchCommand(Long version, Long vendorCompanyId, List<Line> lines) {
            this(version, vendorCompanyId, lines, false);
        }

        public record Line(Long itemId, Long productSettingId) {}
    }

    /**
     * redispatch: 온우림에서 취소돼 다시 발주하는 주문(#1109). liveSimilar: 같은 브랜드에서 발주돼 진행 중인 비슷한 주문 —
     * 있으면 확인을 받아야 발주한다.
     */
    record DispatchOptions(List<String> missing, List<Vendor> vendors, boolean redispatch, List<LiveSimilar> liveSimilar) {

        /**
         * progressStatus: 온우림 진행(PENDING·ACCEPTED, 확인 전이면 null). matched: 비슷한 주문 일치 항목 이름.
         * deliveryTimeType·deliveryTimeCustom(#1159): 배송시간 형식(DeliveryTimeType 이름)과 직접입력 문구 — 화면이 주문 목록과 같게 표시
         */
        public record LiveSimilar(Long orderId, String orderNo, String onurimOrderNumber, String vendorName,
                                  String progressStatus, String receiverName, String placeName,
                                  java.time.LocalDateTime deliveryAt, String deliveryTimeType, String deliveryTimeCustom,
                                  String itemSummary, List<String> matched) {}

        public record Vendor(Long companyId, String name, List<Product> products) {}

        /** settingId = 판매 설정 id, onurimPrice = 발주가(상품가 + 수주사 수수료) */
        public record Product(Long settingId, Long onurimProductId, String name, String category, long onurimPrice) {}
    }
}
