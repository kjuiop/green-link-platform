package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.OrderLookupRequest;
import com.greenlink.shop.adapter.in.web.dto.OrderResponse;
import com.greenlink.shop.adapter.in.web.dto.PlaceOrderRequest;
import com.greenlink.shopcore.application.order.usecase.ShopOrderUseCase;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ShopCustomerOrderController {

    private final ShopOrderUseCase orderUseCase;
    private final ClientIpResolver clientIp;

    public ShopCustomerOrderController(ShopOrderUseCase orderUseCase, ClientIpResolver clientIp) {
        this.orderUseCase = orderUseCase;
        this.clientIp = clientIp;
    }

    @PostMapping("/api/shop/brands/{slug}/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse place(@PathVariable String slug, @Valid @RequestBody PlaceOrderRequest request,
                               HttpServletRequest http) {
        return OrderResponse.from(orderUseCase.place(slug, request.toCommand(), clientIp.resolve(http),
            clientIp.userKey(http)));
    }

    @PostMapping("/api/shop/brands/{slug}/orders/lookup")
    public OrderResponse lookup(@PathVariable String slug, @Valid @RequestBody OrderLookupRequest request,
                                HttpServletRequest http) {
        return OrderResponse.from(orderUseCase.lookup(slug, request.orderNo(), request.phone(), clientIp.resolve(http)));
    }
}
