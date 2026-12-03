package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.ReadEventRequest;
import com.greenlink.shop.adapter.in.web.dto.ReadEventResponse;
import com.greenlink.shopcore.application.ai.usecase.AiReadUseCase;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ShopCustomerAiController {

    private final AiReadUseCase aiReadUseCase;
    private final ClientIpResolver clientIp;

    public ShopCustomerAiController(AiReadUseCase aiReadUseCase, ClientIpResolver clientIp) {
        this.aiReadUseCase = aiReadUseCase;
        this.clientIp = clientIp;
    }

    @PostMapping("/api/shop/brands/{slug}/ai/read-event")
    public ReadEventResponse readEvent(@PathVariable String slug, @Valid @RequestBody ReadEventRequest request,
                                       HttpServletRequest http) {
        return ReadEventResponse.from(aiReadUseCase.readEvent(slug, request.text(), clientIp.resolve(http)));
    }
}
