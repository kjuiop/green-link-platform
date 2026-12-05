package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.InterpretRequest;
import com.greenlink.shop.adapter.in.web.dto.InterpretResponse;
import com.greenlink.shop.adapter.in.web.dto.ReadEventImageRequest;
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

import java.util.LinkedHashMap;
import java.util.Map;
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
            request.text(), null, () -> ReadEventResponse.from(
                aiReadUseCase.readEvent(slug, request.text(), clientIp.resolve(http), userKey)));
    }

    /** 캡처 이미지 읽기. 대화 기록에는 이미지 대신 "[이미지]" 와 함께 보낸 문구만 남긴다(이미지는 저장하지 않음). */
    @PostMapping("/api/shop/brands/{slug}/ai/read-event-image")
    public ReadEventResponse readEventImage(@PathVariable String slug, @Valid @RequestBody ReadEventImageRequest request,
                                            @RequestHeader(value = CONVERSATION_HEADER, required = false) String conversationId,
                                            HttpServletRequest http) {
        String userKey = clientIp.userKey(http);
        String text = request.text() == null ? "" : request.text().trim();
        String input = text.isEmpty() ? "[이미지]" : "[이미지] " + text;
        return recorded(slug, conversationId, userKey, ConversationStage.HOME, ConversationLogKind.READ_EVENT,
            input, null, () -> ReadEventResponse.from(
                aiReadUseCase.readEventImage(slug, request.image(), request.text(), clientIp.resolve(http), userKey)));
    }

    /** 채팅에서 규칙이 못 읽은 답변 한 문장(일시·업체 선호)을 해석한다. */
    @PostMapping("/api/shop/brands/{slug}/ai/interpret")
    public InterpretResponse interpret(@PathVariable String slug, @Valid @RequestBody InterpretRequest request,
                                       @RequestHeader(value = CONVERSATION_HEADER, required = false) String conversationId,
                                       HttpServletRequest http) {
        String userKey = clientIp.userKey(http);
        ConversationStage stage = request.kind() == InterpretKind.SCHEDULE ? ConversationStage.EVENT : ConversationStage.VENDOR;
        // 일시 해석은 행사 종류·알려진 일정까지 보고 답하므로, 나중에 되짚을 수 있게 맥락도 남긴다
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("eventKind", request.eventKind());
        context.put("knownSchedules", request.knownSchedules());
        return recorded(slug, conversationId, userKey, stage, ConversationLogKind.INTERPRET, request.text(), context,
            () -> InterpretResponse.from(aiInterpretUseCase.interpret(slug, request.toCommand(), clientIp.resolve(http),
                userKey)));
    }

    /**
     * 응답 또는 실패 코드를 고객 원문과 함께 대화 기록에 남긴다. 기록은 응답을 막지 않는다.
     * detail: 맥락이 없으면 응답 JSON 그대로, 있으면 {"context":..., "response":...}. 실패면 response 대신 {"error": 코드}.
     */
    private <T> T recorded(String slug, String conversationId, String userKey, ConversationStage stage,
                           ConversationLogKind kind, String input, Map<String, Object> context, Supplier<T> call) {
        Object outcome = null;
        try {
            T response = call.get();
            outcome = response;
            return response;
        } catch (ShopBusinessException e) {
            outcome = Map.of("error", e.getErrorCode().getCode());
            throw e;
        } catch (RuntimeException e) {
            outcome = Map.of("error", e.getClass().getSimpleName());
            throw e;
        } finally {
            Object detail = outcome;
            if (context != null) {
                Map<String, Object> wrapped = new LinkedHashMap<>();
                wrapped.put("context", context);
                wrapped.put("response", outcome);
                detail = wrapped;
            }
            conversationLog.recordAi(slug, conversationId, userKey, stage, kind, input, toJson(detail));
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
