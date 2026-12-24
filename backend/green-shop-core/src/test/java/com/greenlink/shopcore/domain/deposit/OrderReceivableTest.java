package com.greenlink.shopcore.domain.deposit;

import com.greenlink.shopcore.domain.deposit.model.OrderReceivable;
import com.greenlink.shopcore.domain.deposit.model.ReceivableStatus;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OrderReceivableTest {

    private static ReceivableStatus status(long sale, long allocated) {
        return new OrderReceivable(1L, sale, allocated).status(OrderChannel.PHONE);
    }

    @Test
    void 입금_상태_경계() {
        assertThat(status(0, 0)).isEqualTo(ReceivableStatus.NONE);          // 결제 전·취소
        assertThat(status(100000, 0)).isEqualTo(ReceivableStatus.UNPAID);
        assertThat(status(100000, 1)).isEqualTo(ReceivableStatus.PARTIAL);
        assertThat(status(100000, 99999)).isEqualTo(ReceivableStatus.PARTIAL);
        assertThat(status(100000, 100000)).isEqualTo(ReceivableStatus.PAID);
        assertThat(status(100000, 100001)).isEqualTo(ReceivableStatus.OVERPAID);
        assertThat(status(0, 50000)).isEqualTo(ReceivableStatus.OVERPAID);   // 입금 뒤 취소
    }

    @Test
    void AI_flower_주문은_PG_로_미수_계산_안_함() {
        assertThat(new OrderReceivable(1L, 100000, 0).status(OrderChannel.AI_FLOWER)).isEqualTo(ReceivableStatus.PG);
    }

    @Test
    void 미수금은_매출_빼기_배분() {
        assertThat(new OrderReceivable(1L, 100000, 40000).outstanding()).isEqualTo(60000);
        assertThat(new OrderReceivable(1L, 0, 40000).outstanding()).isEqualTo(-40000);
    }
}
