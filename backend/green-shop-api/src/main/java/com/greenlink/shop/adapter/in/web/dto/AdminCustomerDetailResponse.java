package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.customer.dto.CustomerDetailView;
import com.greenlink.shopcore.domain.customer.model.MemberAccount;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 고객 상세. 회원 정보는 가입 방식·아이디(문의 응대)·가입일·광고 수신만 — 선택 정보는 보여 주지 않는다.
 * 비회원이면 회원 값은 null(광고 수신 false). withdrawnAt 은 마지막 탈퇴 시각(재가입해도 남음).
 */
public record AdminCustomerDetailResponse(Long id, String type, String name, String phone, long orderCount,
                                          long paidAmount, LocalDateTime lastOrderAt, LocalDateTime createdAt,
                                          String memo, String memoUpdatedByName, LocalDateTime memoUpdatedAt,
                                          String loginMethod, String loginId, LocalDateTime joinedAt,
                                          boolean marketingAgreed, LocalDateTime marketingAgreedAt,
                                          LocalDateTime withdrawnAt, AdminCustomerProfileInfo profile,
                                          List<AdminOrderListResponse.Row> orders) {

    public static AdminCustomerDetailResponse from(CustomerDetailView v, LocalDateTime now) {
        ShopCustomer c = v.customer();
        MemberAccount a = c.getAccount();
        boolean marketing = a != null && a.getConsent() != null && a.getConsent().marketingAgreed();
        return new AdminCustomerDetailResponse(c.getId(), c.getType().name(), c.getName(), c.getPhone(),
            v.stats().orderCount(), v.stats().paidAmount(), c.getLastOrderAt(), c.getCreatedAt(), c.getMemo(),
            c.getMemoUpdatedByName(), c.getMemoUpdatedAt(),
            AdminCustomerMemberInfo.loginMethod(a), a == null ? null : a.getLoginId(),
            a == null ? null : a.getJoinedAt(), marketing, marketing ? a.getConsent().marketingAgreedAt() : null,
            c.getWithdrawnAt(), AdminCustomerProfileInfo.from(c),
            v.recentOrders().stream().map(o -> AdminOrderListResponse.Row.from(o, now)).toList());
    }
}
