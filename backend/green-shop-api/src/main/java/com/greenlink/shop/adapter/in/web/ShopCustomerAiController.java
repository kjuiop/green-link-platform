package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.InterpretRequest;
import com.greenlink.shop.adapter.in.web.dto.InterpretResponse;
import com.greenlink.shop.adapter.in.web.dto.ReadEventRequest;
import com.greenlink.shop.adapter.in.web.dto.ReadEventResponse;
import com.greenlink.shopcore.application.ai.dto.InterpretKind;
import com.greenlink.shopcore.application.ai.usecase.AiInterpretUseCase;
import com.greenlink.shopcore.application.ai.usecase.AiReadUseCase;
import com.greenlink.shopcore.application.conversation.usecase.ConversationLogUseCase;
import com.greenlink.shopcore.domain.conversation.model.ConversationLogKind;
import com.greenlink.shopcore.domain.conversation.model.ConversationStage;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

import java.util.function.Supplier;

@RestController
public class ShopCustomerAiController {

    /** wreath 가 대화마다 만드는 UUID. 대화 기록을 한 대화로 묶는다(없으면 기록하지 않음). */
    static final String CONVERSATION_HEADER = "X-Wreath-Conversation";

    private final AiReadUseCase aiReadUseCase;
    private final AiInterpretUseCase aiInterpretUseCase;
    private final ConversationLogUseCase conversationLog;
    private final ClientIpResolver clientIp;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    public ShopCustomerAiController(AiReadUseCase aiReadUseCase, AiInterpretUseCase aiInterpretUseCase,
                                    ConversationLogUseCase conversationLog, ClientIpResolver clientIp) {
        this.aiReadUseCase = aiReadUseCase;
        this.aiInterpretUseCase = aiInterpretUseCase;
        this.conversationLog = conversationLog;
        this.clientIp = clientIp;
    }

    @PostMapping("/api/shop/brands/{slug}/ai/read-event")
    public ReadEventResponse readEvent(@PathVariable String slug, @Valid @RequestBody ReadEventRequest request,
                                       @RequestHeader(value = CONVERSATION_HEADER, required = false) String conversationId,
                                       HttpServletRequest http) {
        String userKey = clientIp.userKey(http);
        return recorded(slug, conversationId, userKey, ConversationStage.HOME, ConversationLogKind.READ_EVENT,
            request.text(), () -> ReadEventResponse.from(
                aiReadUseCase.readEvent(slug, request.text(), clientIp.resolve(http), userKey)));
    }

    /** 채팅에서 규칙이 못 읽은 답변 한 문장(일시·업체 선호)을 해석한다. */
    @PostMapping("/api/shop/brands/{slug}/ai/interpret")
    public InterpretResponse interpret(@PathVariable String slug, @Valid @RequestBody InterpretRequest request,
                                       @RequestHeader(value = CONVERSATION_HEADER, required = false) String conversationId,
                                       HttpServletRequest http) {
        String userKey = clientIp.userKey(http);
        ConversationStage stage = request.kind() == InterpretKind.SCHEDULE ? ConversationStage.EVENT : ConversationStage.VENDOR;
        return recorded(slug, conversationId, userKey, stage, ConversationLogKind.INTERPRET, request.text(),
            () -> InterpretResponse.from(aiInterpretUseCase.interpret(slug, request.toCommand(), clientIp.resolve(http),
                userKey)));
    }

    /** 응답(JSON) 또는 실패 코드를 고객 원문과 함께 대화 기록에 남긴다. 기록은 응답을 막지 않는다. */
    private <T> T recorded(String slug, String conversationId, String userKey, ConversationStage stage,
                           ConversationLogKind kind, String input, Supplier<T> call) {
        String detail = null;
        try {
            T response = call.get();
            detail = toJson(response);
            return response;
        } catch (ShopBusinessException e) {
            detail = "{\"error\":\"" + e.getErrorCode().getCode() + "\"}";
            throw e;
        } catch (RuntimeException e) {
            detail = "{\"error\":\"" + e.getClass().getSimpleName() + "\"}";
            throw e;
        } finally {
            conversationLog.recordAi(slug, conversationId, userKey, stage, kind, input, detail);
        }
    }

    private String toJson(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
