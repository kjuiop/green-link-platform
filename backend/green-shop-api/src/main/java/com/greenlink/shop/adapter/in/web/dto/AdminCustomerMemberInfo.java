package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.customer.model.MemberAccount;

/**
 * 고객 관리에 보여 주는 회원 정보. 선택 정보(성별·연령대·생일·출생연도)와 비밀번호·카카오 회원번호는 관리자에게 보여 주지 않는다.
 */
final class AdminCustomerMemberInfo {

    private AdminCustomerMemberInfo() {}

    /** 가입 방식: ID(아이디·비밀번호), KAKAO, ID_KAKAO(둘 다), 비회원이면 null */
    static String loginMethod(MemberAccount a) {
        if (a == null) {
            return null;
        }
        boolean id = a.getLoginId() != null;
        boolean kakao = a.getKakaoId() != null;
        if (id && kakao) {
            return "ID_KAKAO";
        }
        if (kakao) {
            return "KAKAO";
        }
        return id ? "ID" : null;
    }
}
