package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.ConversationMessagesRequest;
import com.greenlink.shopcore.application.conversation.usecase.ConversationLogUseCase;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** wreath 가 화면 메시지를 남긴다. 저장 여부와 관계없이 204(고객 화면은 결과를 기다리지 않음). */
@RestController
public class ShopConversationLogController {

    private final ConversationLogUseCase conversationLogUseCase;
    private final ClientIpResolver clientIp;

    public ShopConversationLogController(ConversationLogUseCase conversationLogUseCase, ClientIpResolver clientIp) {
        this.conversationLogUseCase = conversationLogUseCase;
        this.clientIp = clientIp;
    }

    @PostMapping("/api/shop/brands/{slug}/conversations/{conversationId}/messages")
    public ResponseEntity<Void> record(@PathVariable String slug, @PathVariable String conversationId,
                                       @Valid @RequestBody ConversationMessagesRequest request, HttpServletRequest http) {
        conversationLogUseCase.recordMessages(slug, conversationId, clientIp.userKey(http), clientIp.resolve(http),
            request.toCommands());
        return ResponseEntity.noContent().build();
    }
}
