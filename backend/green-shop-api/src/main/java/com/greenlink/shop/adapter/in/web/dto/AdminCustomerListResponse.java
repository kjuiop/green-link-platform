package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.customer.dto.CustomerListView;
import com.greenlink.shopcore.application.customer.dto.CustomerSummary;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;

import java.time.LocalDateTime;
import java.util.List;

public record AdminCustomerListResponse(List<Row> items, long total, int page, int size) {

    private static final int MEMO_PREVIEW = 40;

    /**
     * orderCount·paidAmount: 결제 완료 이후 주문만. phone: 숫자만(관리자 모두 전체 번호).
     * loginMethod: 회원 가입 방식(비회원 null), withdrawnAt: 마지막 탈퇴 시각(재가입해도 남음)
     * segment·companyName: 거래처 정보(#1095)
     */
    public record Row(Long id, String type, String name, String phone, long orderCount, long paidAmount,
                      LocalDateTime lastOrderAt, LocalDateTime createdAt, String memoPreview, String loginMethod,
                      LocalDateTime withdrawnAt, String segment, String companyName,
                      java.math.BigDecimal defaultPointRate, long pointBalance) {
        /** defaultPointRate: 고객 기본 적립률 %(#1207, 미설정 null), pointBalance: 보유 포인트 */
        static Row from(CustomerSummary s, Integer rateBp, long balance) {
            ShopCustomer c = s.customer();
            return new Row(c.getId(), c.getType().name(), c.getName(), c.getPhone(), s.stats().orderCount(),
                s.stats().paidAmount(), c.getLastOrderAt(), c.getCreatedAt(), preview(c.getMemo()),
                AdminCustomerMemberInfo.loginMethod(c.getAccount()), c.getWithdrawnAt(),
                c.getProfile().segment().name(), c.getProfile().companyName(),
                com.greenlink.shopcore.domain.point.model.PointRate.toPercent(rateBp), balance);
        }
    }

    /** 메모 첫 줄, 길면 자른다 */
    static String preview(String memo) {
        if (memo == null || memo.isBlank()) {
            return null;
        }
        String first = memo.strip().lines().findFirst().orElse("").strip();
        return first.length() > MEMO_PREVIEW ? first.substring(0, MEMO_PREVIEW) + "…" : first;
    }

    public static AdminCustomerListResponse from(CustomerListView v) {
        return from(v, java.util.Map.of(), java.util.Map.of());
    }

    public static AdminCustomerListResponse from(CustomerListView v, java.util.Map<Long, Integer> rates,
                                                 java.util.Map<Long, Long> balances) {
        return new AdminCustomerListResponse(v.items().stream()
            .map(s -> Row.from(s, rates.get(s.customer().getId()), balances.getOrDefault(s.customer().getId(), 0L)))
            .toList(), v.total(), v.page(), v.size());
    }
}
