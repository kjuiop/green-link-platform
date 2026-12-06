package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.customer.dto.CustomerDetailView;
import com.greenlink.shopcore.application.customer.dto.CustomerListView;
import com.greenlink.shopcore.application.customer.dto.CustomerSummary;
import com.greenlink.shopcore.domain.customer.model.CustomerOrderStats;
import com.greenlink.shopcore.domain.customer.model.MemberAccount;
import com.greenlink.shopcore.domain.customer.model.MemberConsent;
import com.greenlink.shopcore.domain.customer.model.MemberProfile;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerType;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AdminCustomerResponseTest {

    private static final LocalDateTime JOINED = LocalDateTime.of(2026, 12, 1, 9, 0);
    private static final LocalDateTime WITHDRAWN = LocalDateTime.of(2026, 11, 20, 18, 30);
    private static final MemberProfile PROFILE = new MemberProfile("MALE", "30대", "0101", "1990");

    private static ShopCustomer customer(ShopCustomerType type, MemberAccount account) {
        ShopCustomer c = ShopCustomer.restore(30L, 1L, 7L, "01012345678", "김민수", type, null, null, null, null, JOINED, null);
        return account == null ? c : c.withAccount(account);
    }

    private static MemberAccount account(String loginId, String kakaoId, boolean marketing) {
        return new MemberAccount(loginId, loginId == null ? null : "hash", kakaoId, PROFILE,
            new MemberConsent("v1", "v1", JOINED, JOINED, marketing, marketing ? JOINED : null), JOINED, 0, null);
    }

    private static AdminCustomerListResponse.Row row(ShopCustomer c) {
        return AdminCustomerListResponse.from(new CustomerListView(
            List.of(new CustomerSummary(c, new CustomerOrderStats(0, 0))), 1, 0, 20)).items().get(0);
    }

    private static AdminCustomerDetailResponse detail(ShopCustomer c) {
        return AdminCustomerDetailResponse.from(new CustomerDetailView(c, new CustomerOrderStats(0, 0), List.of()), JOINED);
    }

    @Test
    void 가입_방식을_아이디_카카오_둘_다로_구분한다() {
        assertThat(row(customer(ShopCustomerType.MEMBER, account("minsu01", null, false))).loginMethod()).isEqualTo("ID");
        assertThat(row(customer(ShopCustomerType.MEMBER, account(null, "k1", false))).loginMethod()).isEqualTo("KAKAO");
        assertThat(row(customer(ShopCustomerType.MEMBER, account("minsu01", "k1", false))).loginMethod()).isEqualTo("ID_KAKAO");
        assertThat(row(customer(ShopCustomerType.GUEST, null)).loginMethod()).isNull();
    }

    @Test
    void 회원_상세에_가입일_아이디_광고_수신을_보여_준다() {
        AdminCustomerDetailResponse d = detail(customer(ShopCustomerType.MEMBER, account("minsu01", "k1", true)));

        assertThat(d.loginMethod()).isEqualTo("ID_KAKAO");
        assertThat(d.loginId()).isEqualTo("minsu01");
        assertThat(d.joinedAt()).isEqualTo(JOINED);
        assertThat(d.marketingAgreed()).isTrue();
        assertThat(d.marketingAgreedAt()).isEqualTo(JOINED);
        assertThat(d.withdrawnAt()).isNull();
    }

    @Test
    void 탈퇴한_비회원은_회원_값_없이_탈퇴_시각만_보여_준다() {
        ShopCustomer c = customer(ShopCustomerType.GUEST, null).withWithdrawnAt(WITHDRAWN);

        AdminCustomerDetailResponse d = detail(c);
        assertThat(d.loginMethod()).isNull();
        assertThat(d.loginId()).isNull();
        assertThat(d.joinedAt()).isNull();
        assertThat(d.marketingAgreed()).isFalse();
        assertThat(d.marketingAgreedAt()).isNull();
        assertThat(d.withdrawnAt()).isEqualTo(WITHDRAWN);
        assertThat(row(c).withdrawnAt()).isEqualTo(WITHDRAWN);
    }

    @Test
    void 선택_정보와_비밀번호_카카오_회원번호는_응답에_없다() {
        List<String> forbidden = List.of("gender", "ageRange", "birthday", "birthyear", "passwordHash", "kakaoId");
        for (Class<?> type : List.of(AdminCustomerDetailResponse.class, AdminCustomerListResponse.Row.class)) {
            List<String> fields = Arrays.stream(type.getRecordComponents()).map(c -> c.getName()).toList();
            assertThat(fields).doesNotContainAnyElementsOf(forbidden);
        }
    }
}
