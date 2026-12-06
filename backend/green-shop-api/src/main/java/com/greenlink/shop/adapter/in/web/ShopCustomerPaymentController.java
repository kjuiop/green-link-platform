package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.OrderResponse;
import com.greenlink.shop.adapter.in.web.dto.PaymentConfirmRequest;
import com.greenlink.shopcore.application.payment.dto.PaymentConfig;
import com.greenlink.shopcore.application.payment.usecase.ShopPaymentUseCase;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 고객 결제(토스). 로그인 없이 쓴다: 토스가 paymentKey·주문번호·금액 짝을 확인하고, 서버가 주문 금액·상태·기한을 확인하므로
 * 다른 사람이 남의 주문을 결제 완료로 만들 수 없다.
 */
@RestController
public class ShopCustomerPaymentController {

    private final ShopPaymentUseCase paymentUseCase;
    private final ClientIpResolver clientIp;

    public ShopCustomerPaymentController(ShopPaymentUseCase paymentUseCase, ClientIpResolver clientIp) {
        this.paymentUseCase = paymentUseCase;
        this.clientIp = clientIp;
    }

    @GetMapping("/api/shop/brands/{slug}/payment-config")
    public PaymentConfig config(@PathVariable String slug) {
        return paymentUseCase.config(slug);
    }

    @PostMapping("/api/shop/brands/{slug}/orders/{orderNo}/payment/confirm")
    public OrderResponse confirm(@PathVariable String slug, @PathVariable String orderNo,
                                 @Valid @RequestBody PaymentConfirmRequest request, HttpServletRequest http) {
        return OrderResponse.from(paymentUseCase.confirm(slug, orderNo, request.paymentKey(), request.amount(),
            clientIp.resolve(http)));
    }
}
