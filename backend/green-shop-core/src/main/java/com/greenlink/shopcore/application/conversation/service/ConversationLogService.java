package com.greenlink.shopcore.application.conversation.service;

import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import com.greenlink.shopcore.application.conversation.dto.ConversationMessageCommand;
import com.greenlink.shopcore.application.conversation.usecase.ConversationLogUseCase;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.conversation.model.ConversationLog;
import com.greenlink.shopcore.domain.conversation.model.ConversationLogKind;
import com.greenlink.shopcore.domain.conversation.model.ConversationRole;
import com.greenlink.shopcore.domain.conversation.model.ConversationStage;
import com.greenlink.shopcore.domain.conversation.port.ConversationLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class ConversationLogService implements ConversationLogUseCase {

    private static final Logger log = LoggerFactory.getLogger(ConversationLogService.class);

    static final int MAX_MESSAGES = 20;
    static final int MAX_MESSAGE_LENGTH = 1000;
    static final int MAX_INPUT_LENGTH = 4000;
    static final int MAX_DETAIL_LENGTH = 15000;
    private static final Pattern UUID = Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");

    private final ShopBrandRepository brandRepository;
    private final ConversationLogRepository repository;
    private final SignupRateLimiter rateLimiter;
    private final Clock clock;

    public ConversationLogService(ShopBrandRepository brandRepository, ConversationLogRepository repository,
                                  SignupRateLimiter rateLimiter, Clock clock) {
        this.brandRepository = brandRepository;
        this.repository = repository;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
    }

    @Override
    public void recordMessages(String slug, String conversationId, String userKey, String clientKey,
                               List<ConversationMessageCommand> messages) {
        try {
            if (!recordable(conversationId, userKey) || messages == null || messages.isEmpty()
                || !rateLimiter.tryAcquire(Bucket.CONVERSATION_LOG, clientKey)) {
                return;
            }
            Optional<Long> brandId = brandId(slug);
            if (brandId.isEmpty()) {
                return;
            }
            LocalDateTime now = LocalDateTime.now(clock);
            List<ConversationLog> logs = new ArrayList<>();
            for (ConversationMessageCommand m : messages.subList(0, Math.min(messages.size(), MAX_MESSAGES))) {
                ConversationStage stage = parse(ConversationStage.class, m == null ? null : m.stage());
                ConversationRole role = parse(ConversationRole.class, m == null ? null : m.role());
                String text = m == null ? null : clean(m.text(), MAX_MESSAGE_LENGTH);
                // SYSTEM 은 서버 기록(주문 접수 등) 전용
                if (stage != null && role != null && role != ConversationRole.SYSTEM && text != null) {
                    logs.add(new ConversationLog(null, brandId.get(), conversationId, userKey, stage, role,
                        messageKind(m.kind()), text, null, null, now));
                }
            }
            if (!logs.isEmpty()) {
                repository.saveAll(logs);
            }
        } catch (RuntimeException e) {
            log.warn("conversation.log.failed kind=MESSAGE reason={}", e.toString());
        }
    }

    @Override
    public void recordAi(String slug, String conversationId, String userKey, ConversationStage stage,
                         ConversationLogKind kind, String input, String detail) {
        try {
            String content = clean(input, MAX_INPUT_LENGTH);
            if (!recordable(conversationId, userKey) || stage == null || kind == null || content == null) {
                return;
            }
            Optional<Long> brandId = brandId(slug);
            if (brandId.isEmpty()) {
                return;
            }
            repository.saveAll(List.of(new ConversationLog(null, brandId.get(), conversationId, userKey, stage,
                ConversationRole.CUSTOMER, kind, content, clean(detail, MAX_DETAIL_LENGTH), null,
                LocalDateTime.now(clock))));
        } catch (RuntimeException e) {
            log.warn("conversation.log.failed kind={} reason={}", kind, e.toString());
        }
    }

    @Override
    public void recordOrder(String slug, String conversationId, String userKey, String orderNo, long totalAmount) {
        try {
            if (!recordable(conversationId, userKey) || orderNo == null || orderNo.isBlank()) {
                return;
            }
            Optional<Long> brandId = brandId(slug);
            if (brandId.isEmpty()) {
                return;
            }
            String detail = "{\"orderNo\":\"" + orderNo + "\",\"totalAmount\":" + totalAmount + "}";
            repository.saveAll(List.of(new ConversationLog(null, brandId.get(), conversationId, userKey,
                ConversationStage.ORDER, ConversationRole.SYSTEM, ConversationLogKind.ORDER, "주문 접수 " + orderNo,
                detail, orderNo, LocalDateTime.now(clock))));
        } catch (RuntimeException e) {
            log.warn("conversation.log.failed kind=ORDER reason={}", e.toString());
        }
    }

    private static boolean recordable(String conversationId, String userKey) {
        return userKey != null && conversationId != null && UUID.matcher(conversationId).matches();
    }

    private Optional<Long> brandId(String slug) {
        if (slug == null || slug.isBlank()) {
            return Optional.empty();
        }
        return brandRepository.findBySlug(slug.trim().toLowerCase(Locale.ROOT)).map(ShopBrand::getId);
    }

    private static String clean(String text, int max) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String trimmed = text.strip();
        return trimmed.length() > max ? trimmed.substring(0, max) : trimmed;
    }

    /** 클라이언트는 MESSAGE·NOTICE_ACK 만 남길 수 있다(READ_EVENT·INTERPRET 는 서버 기록). */
    private static ConversationLogKind messageKind(String value) {
        return parse(ConversationLogKind.class, value) == ConversationLogKind.NOTICE_ACK
            ? ConversationLogKind.NOTICE_ACK : ConversationLogKind.MESSAGE;
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String value) {
        if (value == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
