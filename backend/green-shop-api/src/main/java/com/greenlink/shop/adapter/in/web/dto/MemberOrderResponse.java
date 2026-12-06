package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.order.model.ShopOrder;

/**
 * 회원 본인의 주문. 공개 주문 응답에 더해, 내 주문 화면이 진행 상태(꽃집 수락·배송 완료)를
 * 최신으로 다시 조회할 때 쓰는 주문자 휴대폰을 준다. 원가·온우림·꽃집 정보는 여전히 없다.
 */
public record MemberOrderResponse(OrderResponse order, String ordererPhone) {

    public static MemberOrderResponse from(ShopOrder o) {
        return new MemberOrderResponse(OrderResponse.from(o), o.getDetails().ordererPhone());
    }
}
