package com.greenlink.shopcore.domain.deposit.model;

import com.greenlink.shopcore.domain.order.model.OrderChannel;

/** 주문 미수(#1113). sale = 장부 매출 누적, allocated = 유효 배분 합 */
public record OrderReceivable(Long orderId, long sale, long allocated) {

    public long outstanding() {
        return sale - allocated;
    }

    public ReceivableStatus status(OrderChannel channel) {
        if (channel == OrderChannel.AI_FLOWER) {
            return ReceivableStatus.PG;
        }
        if (allocated > sale) {
            return ReceivableStatus.OVERPAID;
        }
        if (sale <= 0) {
            return ReceivableStatus.NONE;
        }
        if (allocated == 0) {
            return ReceivableStatus.UNPAID;
        }
        return allocated < sale ? ReceivableStatus.PARTIAL : ReceivableStatus.PAID;
    }
}
