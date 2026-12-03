package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.InterpretRequest;
import com.greenlink.shop.adapter.in.web.dto.InterpretResponse;
import com.greenlink.shop.adapter.in.web.dto.ReadEventRequest;
import com.greenlink.shop.adapter.in.web.dto.ReadEventResponse;
import com.greenlink.shopcore.application.ai.usecase.AiInterpretUseCase;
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
    private final AiInterpretUseCase aiInterpretUseCase;
    private final ClientIpResolver clientIp;

    public ShopCustomerAiController(AiReadUseCase aiReadUseCase, AiInterpretUseCase aiInterpretUseCase,
                                    ClientIpResolver clientIp) {
        this.aiReadUseCase = aiReadUseCase;
        this.aiInterpretUseCase = aiInterpretUseCase;
        this.clientIp = clientIp;
    }

    @PostMapping("/api/shop/brands/{slug}/ai/read-event")
    public ReadEventResponse readEvent(@PathVariable String slug, @Valid @RequestBody ReadEventRequest request,
                                       HttpServletRequest http) {
        return ReadEventResponse.from(aiReadUseCase.readEvent(slug, request.text(), clientIp.resolve(http),
            clientIp.userKey(http)));
    }

    /** 채팅에서 규칙이 못 읽은 답변 한 문장(일시·업체 선호)을 해석한다. */
    @PostMapping("/api/shop/brands/{slug}/ai/interpret")
    public InterpretResponse interpret(@PathVariable String slug, @Valid @RequestBody InterpretRequest request,
                                       HttpServletRequest http) {
        return InterpretResponse.from(aiInterpretUseCase.interpret(slug, request.toCommand(), clientIp.resolve(http),
            clientIp.userKey(http)));
    }
}
