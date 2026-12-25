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
                      String deliveryTimeCustom) {
        public static Row from(ShopOrder o, LocalDateTime now) {
            List<ShopOrderItem> items = o.getItems();
            ShopOrderItem first = items.get(0);
            String summary = items.size() == 1 ? first.getName() : first.getName() + " 외 " + (items.size() - 1) + "건";
            return new Row(o.getId(), o.getOrderNo(), o.getStatus().name(), o.getCreatedAt(),
                o.getDetails().deliveryAt(), o.getDetails().ordererName(), o.getDetails().receiverName(),
                o.getTotalAmount(), first.getVendorName(), summary, o.getProgress().status(), o.getProgress().vendorName(),
                o.isDelayed(now), o.getIntake().channel().name(), o.getOrderStatus().name(), o.isUnchecked(),
                o.getIntake().timeType().name(), o.getIntake().deliveryTimeCustom());
        }
    }

    public static AdminOrderListResponse from(OrderListResult r, LocalDateTime now) {
        ShopOrderPage p = r.page();
        return new AdminOrderListResponse(p.items().stream().map(o -> Row.from(o, now)).toList(), p.total(), p.page(),
            p.size(), r.totalAmount(), r.uncheckedCount());
    }
}
