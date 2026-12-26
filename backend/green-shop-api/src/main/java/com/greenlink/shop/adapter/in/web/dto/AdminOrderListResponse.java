package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.order.dto.OrderListResult;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderPage;

import java.time.LocalDateTime;
import java.util.List;

/** totalAmount: 같은 조건 판매금액 합, uncheckedCount: 브랜드 전체 미확인 건수(#1085) */
public record AdminOrderListResponse(List<Row> items, long total, int page, int size, long totalAmount,
                                     long uncheckedCount) {

    public record Row(Long id, String orderNo, String status, LocalDateTime createdAt, LocalDateTime deliveryAt,
                      String ordererName, String receiverName, long totalAmount, String vendorName,
                      String itemSummary, String onurimStatus, String onurimVendorName, boolean delayed,
                      String channel, String orderStatus, boolean unchecked, String deliveryTimeType,
                      String deliveryTimeCustom, String evidenceStatus) {
        /** 대시보드·고객 상세처럼 증빙을 보이지 않는 목록(값은 null) */
        public static Row from(ShopOrder o, LocalDateTime now) {
            Row r = from(o, now, null);
            return new Row(r.id(), r.orderNo(), r.status(), r.createdAt(), r.deliveryAt(), r.ordererName(),
                r.receiverName(), r.totalAmount(), r.vendorName(), r.itemSummary(), r.onurimStatus(),
                r.onurimVendorName(), r.delayed(), r.channel(), r.orderStatus(), r.unchecked(), r.deliveryTimeType(),
                r.deliveryTimeCustom(), null);
        }

        /** evidenceStatus: 증빙 PENDING·ISSUED·NOT_REQUIRED(#1200) — 처리 기록이 없으면 PENDING */
        public static Row from(ShopOrder o, LocalDateTime now, String evidenceStatus) {
            List<ShopOrderItem> items = o.getItems();
            ShopOrderItem first = items.get(0);
            String summary = items.size() == 1 ? first.getName() : first.getName() + " 외 " + (items.size() - 1) + "건";
            return new Row(o.getId(), o.getOrderNo(), o.getStatus().name(), o.getCreatedAt(),
                o.getDetails().deliveryAt(), o.getDetails().ordererName(), o.getDetails().receiverName(),
                o.getTotalAmount(), first.getVendorName(), summary, o.getProgress().status(), o.getProgress().vendorName(),
                o.isDelayed(now), o.getIntake().channel().name(), o.getOrderStatus().name(), o.isUnchecked(),
                o.getIntake().timeType().name(), o.getIntake().deliveryTimeCustom(),
                evidenceStatus == null ? "PENDING" : evidenceStatus);
        }
    }

    public static AdminOrderListResponse from(OrderListResult r, LocalDateTime now,
                                              java.util.Map<Long, com.greenlink.shopcore.domain.evidence.model.EvidenceStatus> evidence) {
        ShopOrderPage p = r.page();
        return new AdminOrderListResponse(p.items().stream()
            .map(o -> Row.from(o, now, evidence.containsKey(o.getId()) ? evidence.get(o.getId()).name() : null)).toList(),
            p.total(), p.page(),
            p.size(), r.totalAmount(), r.uncheckedCount());
    }
}
