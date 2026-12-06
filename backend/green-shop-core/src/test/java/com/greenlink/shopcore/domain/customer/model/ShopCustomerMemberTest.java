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

    private static ShopCustomer withMemo(Long id, ShopCustomerType type, String memo, LocalDateTime lastOrderAt) {
        return ShopCustomer.restore(id, 1L, 7L, "0101234567" + id, "김민수", type, memo, 3L, "관리자", NOW, NOW, lastOrderAt);
    }

    @Test
    void 비회원을_합치면_메모를_이어_붙이고_최근_주문은_늦은_쪽() {
        ShopCustomer member = withMemo(1L, ShopCustomerType.MEMBER, "VIP", NOW.minusDays(3));

        member.absorbGuest(withMemo(2L, ShopCustomerType.GUEST, "전화 선호", NOW.minusDays(1)));

        assertThat(member.getMemo()).isEqualTo("VIP\n\n" + ShopCustomer.MERGED_MEMO_HEADER + "\n전화 선호");
        assertThat(member.getLastOrderAt()).isEqualTo(NOW.minusDays(1));
    }

    @Test
    void 합친_메모가_최대_길이를_넘으면_자르고_한쪽만_있으면_그대로() {
        ShopCustomer member = withMemo(1L, ShopCustomerType.MEMBER, "가".repeat(ShopCustomer.MEMO_MAX), NOW);
        member.absorbGuest(withMemo(2L, ShopCustomerType.GUEST, "전화 선호", null));
        assertThat(member.getMemo()).hasSize(ShopCustomer.MEMO_MAX);
        assertThat(member.getLastOrderAt()).isEqualTo(NOW);

        ShopCustomer empty = withMemo(3L, ShopCustomerType.MEMBER, null, null);
        empty.absorbGuest(withMemo(4L, ShopCustomerType.GUEST, "전화 선호", NOW));
        assertThat(empty.getMemo()).isEqualTo("전화 선호");
        assertThat(empty.getMemoUpdatedByName()).isEqualTo("관리자");
    }

    @Test
    void 회원끼리는_합치지_않고_비회원은_번호를_바꿀_수_없다() {
        ShopCustomer member = withMemo(1L, ShopCustomerType.MEMBER, null, null);
        assertThatThrownBy(() -> member.absorbGuest(withMemo(2L, ShopCustomerType.MEMBER, null, null)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withMemo(3L, ShopCustomerType.GUEST, null, null).changePhone("01099998888"))
            .isInstanceOf(ShopBusinessException.class);
    }
}
