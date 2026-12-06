package com.greenlink.core.domain.customerorder.model;

import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.customerorder.CustomerOrderErrorCode;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomerOrderTest {

    private CustomerOrder order(CustomerOrderStatus status) {
        return CustomerOrder.of(1L, 5L, OrderChannel.COUPANG, status, "a", "b", "c", "d", "e", "f", "g",
                1000, LocalDateTime.now(), null, null, LocalDateTime.now(), null);
    }

    @Test
    void 대기와_보류_상태는_승인할_수_있다() {
        for (CustomerOrderStatus status : new CustomerOrderStatus[]{CustomerOrderStatus.PENDING, CustomerOrderStatus.HELD}) {
            CustomerOrder o = order(status);
            LocalDateTime now = LocalDateTime.now();

            o.approve(9L, now);

            assertThat(o.getStatus()).isEqualTo(CustomerOrderStatus.APPROVED);
            assertThat(o.getApprovedBy()).isEqualTo(9L);
            assertThat(o.getApprovedAt()).isEqualTo(now);
        }
    }

    @Test
    void 이미_승인되었거나_취소된_주문은_승인할_수_없다() {
        for (CustomerOrderStatus status : new CustomerOrderStatus[]{CustomerOrderStatus.APPROVED, CustomerOrderStatus.CANCELLED}) {
            CustomerOrder o = order(status);

            assertThatThrownBy(() -> o.approve(9L, LocalDateTime.now()))
                    .isInstanceOf(BusinessException.class)
                    .extracting(e -> ((BusinessException) e).getErrorCode())
                    .isEqualTo(CustomerOrderErrorCode.INVALID_STATE_TRANSITION);
            assertThat(o.getStatus()).isEqualTo(status);
        }
    }

    @Test
    void 대기와_보류_상태는_취소할_수_있다() {
        for (CustomerOrderStatus status : new CustomerOrderStatus[]{CustomerOrderStatus.PENDING, CustomerOrderStatus.HELD}) {
            CustomerOrder o = order(status);

            o.markCancelled();

            assertThat(o.getStatus()).isEqualTo(CustomerOrderStatus.CANCELLED);
        }
    }

    @Test
    void 승인되었거나_취소된_주문은_다시_취소할_수_없다() {
        for (CustomerOrderStatus status : new CustomerOrderStatus[]{CustomerOrderStatus.APPROVED, CustomerOrderStatus.CANCELLED}) {
            CustomerOrder o = order(status);

            assertThatThrownBy(o::markCancelled).isInstanceOf(BusinessException.class);
        }
    }

    @Test
    void 대기는_보류했다가_해제할_수_있다() {
        CustomerOrder o = order(CustomerOrderStatus.PENDING);

        o.hold();
        assertThat(o.getStatus()).isEqualTo(CustomerOrderStatus.HELD);

        o.release();
        assertThat(o.getStatus()).isEqualTo(CustomerOrderStatus.PENDING);
    }

    @Test
    void 대기가_아니면_보류할_수_없고_보류가_아니면_해제할_수_없다() {
        assertThatThrownBy(() -> order(CustomerOrderStatus.APPROVED).hold()).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> order(CustomerOrderStatus.PENDING).release()).isInstanceOf(BusinessException.class);
    }
}
