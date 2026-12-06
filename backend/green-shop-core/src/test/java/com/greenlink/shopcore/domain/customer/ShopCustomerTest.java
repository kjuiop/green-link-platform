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

    @org.junit.jupiter.api.Test
    void 탈퇴하면_계정을_지우고_비회원이_되며_같은_번호로_다시_가입할_수_있다() {
        java.time.LocalDateTime t = java.time.LocalDateTime.of(2026, 12, 5, 10, 0);
        var consent = new com.greenlink.shopcore.domain.customer.model.MemberConsent("v1", "v1", t, null, false, null);
        var c = com.greenlink.shopcore.domain.customer.model.ShopCustomer.newMember(1L, 7L, "01012345678", "김민수",
            com.greenlink.shopcore.domain.customer.model.MemberAccount.join("minsu01", "h",
                com.greenlink.shopcore.domain.customer.model.MemberProfile.EMPTY, consent, t), t);

        c.withdraw(t.plusDays(1));

        org.assertj.core.api.Assertions.assertThat(c.isMember()).isFalse();
        org.assertj.core.api.Assertions.assertThat(c.getAccount()).isNull();
        org.assertj.core.api.Assertions.assertThat(c.getWithdrawnAt()).isEqualTo(t.plusDays(1));
        // 탈퇴 전에 발급된 토큰은 재가입 뒤에도 통과하지 않는다
        c.joinAsMember("김민수", com.greenlink.shopcore.domain.customer.model.MemberAccount.join("minsu02", "h2",
            com.greenlink.shopcore.domain.customer.model.MemberProfile.EMPTY, consent, t.plusDays(2)));
        org.assertj.core.api.Assertions.assertThat(c.acceptsToken(t.plusHours(1))).isFalse();
        org.assertj.core.api.Assertions.assertThat(c.acceptsToken(t.plusDays(2).plusMinutes(1))).isTrue();
    }

    @org.junit.jupiter.api.Test
    void 비회원은_탈퇴할_수_없다() {
        var guest = com.greenlink.shopcore.domain.customer.model.ShopCustomer.guest(1L, 7L, "01012345678", "홍",
            java.time.LocalDateTime.of(2026, 12, 5, 10, 0));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> guest.withdraw(java.time.LocalDateTime.of(2026, 12, 5, 11, 0)))
            .extracting("errorCode").isEqualTo(com.greenlink.shopcore.global.exception.ShopErrorCode.CUSTOMER_UNAUTHORIZED);
    }
}
