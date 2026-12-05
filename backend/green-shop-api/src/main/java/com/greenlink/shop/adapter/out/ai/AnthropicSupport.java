package com.greenlink.shop.adapter.out.ai;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.ToolUseBlock;
import com.greenlink.shopcore.application.ai.dto.AiCredentials;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Map;

/**
 * Anthropic 호출 공통: 호출마다 회사 키로 클라이언트를 만들고 닫는다. 키를 필드에 보관하지 않으며,
 * 로그에는 토큰 수와 예외 클래스·상태코드만 남긴다(원문·키 없음).
 */
final class AnthropicSupport {

    private static final Logger log = LoggerFactory.getLogger(AnthropicSupport.class);

    private AnthropicSupport() {
    }

    static AnthropicClient newClient(AiCredentials credentials, Duration timeout) {
        return AnthropicOkHttpClient.builder().apiKey(credentials.apiKey()).timeout(timeout).maxRetries(1).build();
    }

    /** 강제 tool 호출 요청을 보내고 그 tool 의 입력(JSON → Map)을 돌려준다. 실패는 AI_UNAVAILABLE. */
    static Map<?, ?> callTool(AiCredentials credentials, Duration timeout, MessageCreateParams params, String toolName,
                              String purpose) {
        AnthropicClient client = newClient(credentials, timeout);
        try {
            Message message = client.messages().create(params);
            log.info("ai.usage companyId={} purpose={} model={} inputTokens={} outputTokens={}", credentials.companyId(),
                purpose, credentials.model(), message.usage().inputTokens(), message.usage().outputTokens());
            return toolInput(message, toolName);
        } catch (ShopBusinessException e) {
            throw e;
        } catch (RuntimeException e) {
            log.warn("ai.{} failed companyId={} cause={} status={}", purpose, credentials.companyId(),
                e.getClass().getSimpleName(), statusOf(e));
            throw new ShopBusinessException(ShopErrorCode.AI_UNAVAILABLE);
        } finally {
            client.close();
        }
    }

    static int statusOf(RuntimeException e) {
        return e instanceof AnthropicServiceException s ? s.statusCode() : -1;
    }

    private static Map<?, ?> toolInput(Message message, String toolName) {
        for (ContentBlock block : message.content()) {
            if (block.isToolUse()) {
                ToolUseBlock toolUse = block.asToolUse();
                if (toolName.equals(toolUse.name())) {
                    return toolUse._input().convert(Map.class);
                }
            }
        }
        throw new ShopBusinessException(ShopErrorCode.AI_UNAVAILABLE);
    }
}
