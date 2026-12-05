package com.greenlink.shopcore.domain.customer.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShopCustomerMemberTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 10, 0);

    private static MemberConsent consent(boolean optional) {
        return new MemberConsent("v1", "v1", NOW, optional ? NOW : null, false, null);
    }

    private static MemberAccount account(boolean optional) {
        return MemberAccount.join("minsu01", "hash", new MemberProfile("MALE", "30대", "0229", "1990"), consent(optional), NOW);
    }

    @Test
    void 비회원을_회원으로_전환하면_이름과_계정이_바뀌고_주문_정보는_그대로다() {
        ShopCustomer guest = ShopCustomer.guest(1L, 7L, "01012345678", "주문자", NOW.minusDays(3));

        guest.joinAsMember("김민수", account(true));

        assertThat(guest.getType()).isEqualTo(ShopCustomerType.MEMBER);
        assertThat(guest.getName()).isEqualTo("김민수");
        assertThat(guest.getAccount().getLoginId()).isEqualTo("minsu01");
        assertThat(guest.getLastOrderAt()).isEqualTo(NOW.minusDays(3));
    }

    @Test
    void 이미_회원이면_다시_가입할_수_없다() {
        ShopCustomer member = ShopCustomer.newMember(1L, 7L, "01012345678", "김민수", account(false), NOW);

        assertThatThrownBy(() -> member.joinAsMember("다른이름", account(false)))
            .isInstanceOf(ShopBusinessException.class)
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_ALREADY_MEMBER);
        assertThat(member.getName()).isEqualTo("김민수");
    }

    @Test
    void 회원은_주문해도_가입한_이름을_유지한다() {
        ShopCustomer member = ShopCustomer.newMember(1L, 7L, "01012345678", "김민수", account(false), NOW);
        member.recordOrder("회사대표", NOW.plusDays(1));
        assertThat(member.getName()).isEqualTo("김민수");
        assertThat(member.getLastOrderAt()).isEqualTo(NOW.plusDays(1));

        ShopCustomer guest = ShopCustomer.guest(1L, 7L, "01012345678", "주문자", NOW);
        guest.recordOrder("새이름", NOW.plusDays(1));
        assertThat(guest.getName()).isEqualTo("새이름");
    }

    @Test
    void 선택_정보_동의가_없으면_선택_정보를_저장하지_않는다() {
        assertThat(account(false).getProfile()).isEqualTo(MemberProfile.EMPTY);
        assertThat(account(true).getProfile().birthday()).isEqualTo("0229");
    }

    @Test
    void 다섯_번_연속_틀리면_10분_잠기고_성공하면_초기화된다() {
        MemberAccount a = account(false);
        for (int i = 0; i < 4; i++) {
            a.recordLoginFailure(NOW);
        }
        assertThat(a.isLocked(NOW)).isFalse();
        assertThat(a.getFailedLoginCount()).isEqualTo(4);

        a.recordLoginFailure(NOW);
        assertThat(a.isLocked(NOW.plusMinutes(9))).isTrue();
        assertThat(a.isLocked(NOW.plusMinutes(10))).isFalse();

        assertThat(a.recordLoginSuccess()).isTrue();
        assertThat(a.getLockedUntil()).isNull();
        assertThat(a.recordLoginSuccess()).isFalse();
    }
}
