package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.OrderLookupRequest;
import com.greenlink.shop.adapter.in.web.dto.OrderResponse;
import com.greenlink.shop.adapter.in.web.dto.PlaceOrderRequest;
import com.greenlink.shopcore.application.conversation.usecase.ConversationLogUseCase;
import com.greenlink.shopcore.application.order.usecase.ShopOrderUseCase;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.greenlink.shop.security.ShopCustomerPrincipal;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ShopCustomerOrderController {

    private final ShopOrderUseCase orderUseCase;
    private final ClientIpResolver clientIp;
    private final ConversationLogUseCase conversationLog;

    public ShopCustomerOrderController(ShopOrderUseCase orderUseCase, ClientIpResolver clientIp,
                                       ConversationLogUseCase conversationLog) {
        this.orderUseCase = orderUseCase;
        this.clientIp = clientIp;
        this.conversationLog = conversationLog;
    }

    @PostMapping("/api/shop/brands/{slug}/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse place(@PathVariable String slug, @Valid @RequestBody PlaceOrderRequest request,
                               HttpServletRequest http,
                               @AuthenticationPrincipal ShopCustomerPrincipal member) {
        String userKey = clientIp.userKey(http);
        // 로그인한 회원이면 그 회원 주문으로(비회원은 보내는 분 휴대폰으로 고객 연결)
        ShopOrder order = orderUseCase.place(slug, request.toCommand(), clientIp.resolve(http), userKey,
            member == null ? null : member.customerId(), member == null ? null : member.brandId());
        // 대화와 주문을 잇는다(wreath 가 보낸 대화 ID). 기록 실패는 주문에 영향 없음
        conversationLog.recordOrder(slug, http.getHeader(ShopCustomerAiController.CONVERSATION_HEADER), userKey, order.getOrderNo(),
            order.getTotalAmount());
        return OrderResponse.from(order);
    }

    @PostMapping("/api/shop/brands/{slug}/orders/lookup")
    public OrderResponse lookup(@PathVariable String slug, @Valid @RequestBody OrderLookupRequest request,
                                HttpServletRequest http) {
        return OrderResponse.from(orderUseCase.lookup(slug, request.orderNo(), request.phone(), clientIp.resolve(http)));
    }
}
