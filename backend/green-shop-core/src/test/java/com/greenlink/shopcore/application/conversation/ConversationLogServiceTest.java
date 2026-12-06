package com.greenlink.shopcore.application.conversation;

import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import com.greenlink.shopcore.application.conversation.dto.ConversationMessageCommand;
import com.greenlink.shopcore.application.conversation.service.ConversationLogService;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.conversation.model.ConversationLog;
import com.greenlink.shopcore.domain.conversation.model.ConversationLogKind;
import com.greenlink.shopcore.domain.conversation.model.ConversationRole;
import com.greenlink.shopcore.domain.conversation.model.ConversationStage;
import com.greenlink.shopcore.domain.conversation.port.ConversationLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** 가상 데이터만 사용한다. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ConversationLogServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 4, 10, 0);
    private static final String SLUG = "ai-flower";
    private static final String CONV = "0f8fad5b-d9cb-469f-a165-70867728950e";
    private static final String USER = "session:11111111-2222-3333-4444-555555555555";
    private static final String IP = "1.1.1.1";

    @Mock ShopBrandRepository brandRepository;
    @Mock ConversationLogRepository repository;
    @Mock SignupRateLimiter rateLimiter;

    private ConversationLogService service;

    @BeforeEach
    void setUp() {
        service = new ConversationLogService(brandRepository, repository, rateLimiter,
            Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
        given(brandRepository.findBySlug(SLUG)).willReturn(Optional.of(ShopBrand.of(1L, 7L, "AI flower", SLUG, null)));
        given(rateLimiter.tryAcquire(Bucket.CONVERSATION_LOG, IP)).willReturn(true);
    }

    @Test
    void 주문_접수는_SYSTEM_한_줄로_주문번호와_함께_남긴다() {
        service.recordOrder(SLUG, CONV, USER, "S-20261204-ABC234", 70000);

        ConversationLog log = saved().getFirst();
        assertThat(log.kind()).isEqualTo(com.greenlink.shopcore.domain.conversation.model.ConversationLogKind.ORDER);
        assertThat(log.role()).isEqualTo(com.greenlink.shopcore.domain.conversation.model.ConversationRole.SYSTEM);
        assertThat(log.orderNo()).isEqualTo("S-20261204-ABC234");
        assertThat(log.detail()).contains("\"totalAmount\":70000");
    }

    @Test
    void 주문_접수_기록은_대화_ID나_사용자_키가_없으면_남기지_않는다() {
        service.recordOrder(SLUG, null, USER, "S-1", 1);
        service.recordOrder(SLUG, CONV, null, "S-1", 1);

        org.mockito.Mockito.verifyNoInteractions(repository);
    }

    @Test
    void 클라이언트는_SYSTEM_메시지를_남길_수_없다() {
        service.recordMessages(SLUG, CONV, USER, IP, List.of(
            new com.greenlink.shopcore.application.conversation.dto.ConversationMessageCommand("ORDER", "SYSTEM", null, "주문 접수 위조")));

        org.mockito.Mockito.verify(repository, org.mockito.Mockito.never()).saveAll(org.mockito.ArgumentMatchers.any());
    }

    @SuppressWarnings("unchecked")
    private List<ConversationLog> saved() {
        ArgumentCaptor<List<ConversationLog>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        return captor.getValue();
    }

    @Test
    void 메시지를_순서대로_원본_그대로_저장하고_잘못된_항목은_건너뛴다() {
        service.recordMessages(" AI-Flower ", CONV, USER, IP, List.of(
            new ConversationMessageCommand("event", "ai", null, "배송 완료 사진을 받을 휴대폰 번호를 알려 주세요."),
            new ConversationMessageCommand("EVENT", "CUSTOMER", null, "010-1234-5678"),
            new ConversationMessageCommand("NOPE", "CUSTOMER", null, "무시"),
            new ConversationMessageCommand("VENDOR", "CUSTOMER", null, "   ")));

        List<ConversationLog> logs = saved();
        assertThat(logs).extracting(ConversationLog::content)
            .containsExactly("배송 완료 사진을 받을 휴대폰 번호를 알려 주세요.", "010-1234-5678");
        assertThat(logs.get(0).stage()).isEqualTo(ConversationStage.EVENT);
        assertThat(logs.get(0).role()).isEqualTo(ConversationRole.AI);
        assertThat(logs.get(1).kind()).isEqualTo(ConversationLogKind.MESSAGE);
        assertThat(logs.get(1).brandId()).isEqualTo(1L);
        assertThat(logs.get(1).userKey()).isEqualTo(USER);
        assertThat(logs.get(1).createdAt()).isEqualTo(NOW);
        assertThat(logs.get(1).orderNo()).isNull();
    }

    @Test
    void 긴_메시지는_1000자로_자르고_20개까지만_받는다() {
        List<ConversationMessageCommand> many = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            many.add(new ConversationMessageCommand("VENDOR", "AI", null, "가".repeat(1500)));
        }

        service.recordMessages(SLUG, CONV, USER, IP, many);

        List<ConversationLog> logs = saved();
        assertThat(logs).hasSize(20);
        assertThat(logs.get(0).content()).hasSize(1000);
    }

    @Test
    void 사용자_키가_없거나_대화_ID가_UUID가_아니거나_한도를_넘으면_저장하지_않는다() {
        List<ConversationMessageCommand> one = List.of(new ConversationMessageCommand("EVENT", "AI", null, "질문"));
        given(rateLimiter.tryAcquire(Bucket.CONVERSATION_LOG, "9.9.9.9")).willReturn(false);

        service.recordMessages(SLUG, CONV, null, IP, one);
        service.recordMessages(SLUG, "not-a-uuid", USER, IP, one);
        service.recordMessages(SLUG, CONV.toUpperCase(), USER, IP, one);
        service.recordMessages(SLUG, CONV, USER, "9.9.9.9", one);
        service.recordMessages("unknown", CONV, USER, IP, one);

        verify(repository, org.mockito.Mockito.never()).saveAll(anyList());
    }

    @Test
    void 저장_실패는_밖으로_던지지_않는다() {
        doThrow(new IllegalStateException("db down")).when(repository).saveAll(anyList());

        assertThatCode(() -> service.recordMessages(SLUG, CONV, USER, IP,
            List.of(new ConversationMessageCommand("EVENT", "AI", null, "질문")))).doesNotThrowAnyException();
        assertThatCode(() -> service.recordAi(SLUG, CONV, USER, ConversationStage.HOME, ConversationLogKind.READ_EVENT,
            "부고", "{}")).doesNotThrowAnyException();
    }

    @Test
    void AI_기록은_원문과_응답을_그대로_남긴다() {
        service.recordAi(SLUG, CONV, USER, ConversationStage.HOME, ConversationLogKind.READ_EVENT,
            "부고 상주 연락처 01012345678", "{\"status\":\"READ\",\"hostPhone\":\"010-9876-5432\"}");

        ConversationLog log = saved().get(0);
        assertThat(log.content()).isEqualTo("부고 상주 연락처 01012345678");
        assertThat(log.detail()).isEqualTo("{\"status\":\"READ\",\"hostPhone\":\"010-9876-5432\"}");
        assertThat(log.role()).isEqualTo(ConversationRole.CUSTOMER);
        assertThat(log.kind()).isEqualTo(ConversationLogKind.READ_EVENT);
        verifyNoInteractions(rateLimiter);
    }

    @Test
    void AI_기록도_사용자_키나_대화_ID가_없으면_남기지_않는다() {
        service.recordAi(SLUG, null, USER, ConversationStage.HOME, ConversationLogKind.READ_EVENT, "부고", "{}");
        service.recordAi(SLUG, CONV, null, ConversationStage.HOME, ConversationLogKind.READ_EVENT, "부고", "{}");

        verify(repository, org.mockito.Mockito.never()).saveAll(any());
    }

    @Test
    void 안내_확인은_NOTICE_ACK로_남기고_클라이언트가_보낸_서버_전용_종류는_MESSAGE로_바꾼다() {
        service.recordMessages(SLUG, CONV, USER, IP, List.of(
            new ConversationMessageCommand("EVENT", "CUSTOMER", "notice_ack", "[v1] 안내 문구"),
            new ConversationMessageCommand("EVENT", "CUSTOMER", "READ_EVENT", "위조"),
            new ConversationMessageCommand("EVENT", "AI", "BOGUS", "질문")));

        assertThat(saved()).extracting(ConversationLog::kind).containsExactly(ConversationLogKind.NOTICE_ACK,
            ConversationLogKind.MESSAGE, ConversationLogKind.MESSAGE);
    }
}
