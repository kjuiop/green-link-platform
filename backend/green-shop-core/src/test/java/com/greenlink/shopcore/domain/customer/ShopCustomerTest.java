package com.greenlink.shopcore.domain.customer;

import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerType;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShopCustomerTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 10, 0);

    @Test
    void 첫_주문으로_비회원_고객을_만든다() {
        ShopCustomer c = ShopCustomer.guest(1L, 7L, "01012345678", " 홍길동 ", NOW);

        assertThat(c.getType()).isEqualTo(ShopCustomerType.GUEST);
        assertThat(c.getName()).isEqualTo("홍길동");
        assertThat(c.getCreatedAt()).isEqualTo(NOW);
        assertThat(c.getLastOrderAt()).isEqualTo(NOW);
        assertThat(c.getMemo()).isNull();
    }

    @Test
    void 새_주문이면_이름을_최근_이름으로_바꾸고_최근_주문_시각을_갱신한다() {
        ShopCustomer c = ShopCustomer.guest(1L, 7L, "01012345678", "홍길동", NOW);

        c.recordOrder("홍길순", NOW.plusDays(1));

        assertThat(c.getName()).isEqualTo("홍길순");
        assertThat(c.getLastOrderAt()).isEqualTo(NOW.plusDays(1));
    }

    @Test
    void 빈_이름이나_더_이른_시각은_기존_값을_지킨다() {
        ShopCustomer c = ShopCustomer.guest(1L, 7L, "01012345678", "홍길동", NOW);

        c.recordOrder(" ", NOW.minusDays(1));

        assertThat(c.getName()).isEqualTo("홍길동");
        assertThat(c.getLastOrderAt()).isEqualTo(NOW);
    }

    @Test
    void 메모를_쓰면_앞뒤_공백을_정리하고_수정자와_시각을_남긴다() {
        ShopCustomer c = ShopCustomer.guest(1L, 7L, "01012345678", "홍길동", NOW);

        c.updateMemo("  리본 문구 꼼꼼히 확인 요청\n전화 선호  ", 9L, "김관리", NOW.plusHours(1));

        assertThat(c.getMemo()).isEqualTo("리본 문구 꼼꼼히 확인 요청\n전화 선호");
        assertThat(c.getMemoUpdatedBy()).isEqualTo(9L);
        assertThat(c.getMemoUpdatedByName()).isEqualTo("김관리");
        assertThat(c.getMemoUpdatedAt()).isEqualTo(NOW.plusHours(1));
    }

    @Test
    void 메모를_비우면_지운다() {
        ShopCustomer c = ShopCustomer.guest(1L, 7L, "01012345678", "홍길동", NOW);
        c.updateMemo("메모", 9L, "김관리", NOW);

        c.updateMemo("   ", 9L, "김관리", NOW.plusHours(1));

        assertThat(c.getMemo()).isNull();
        assertThat(c.getMemoUpdatedAt()).isEqualTo(NOW.plusHours(1));
    }

    @Test
    void 메모가_1000자를_넘으면_거부한다() {
        ShopCustomer c = ShopCustomer.guest(1L, 7L, "01012345678", "홍길동", NOW);
        c.updateMemo("가".repeat(1000), 9L, null, NOW);

        assertThatThrownBy(() -> c.updateMemo("가".repeat(1001), 9L, null, NOW))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.CUSTOMER_MEMO_INVALID));
        assertThat(c.getMemo()).hasSize(1000);
    }
}
