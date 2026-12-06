package com.greenlink.shopcore.application.conversation;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.conversation.service.ConversationLogQueryService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.conversation.model.ConversationLog;
import com.greenlink.shopcore.domain.conversation.model.ConversationLogKind;
import com.greenlink.shopcore.domain.conversation.model.ConversationRole;
import com.greenlink.shopcore.domain.conversation.model.ConversationStage;
import com.greenlink.shopcore.domain.conversation.model.ConversationSummaryPage;
import com.greenlink.shopcore.domain.conversation.port.ConversationLogRepository;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerType;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ConversationLogQueryServiceTest {

    private static final ManagementActor ACTOR = new ManagementActor(9L, 7L, ShopRole.BRAND_ADMIN);
    private static final String CID = "11111111-2222-3333-4444-555555555555";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 10, 0);

    @Mock ConversationLogRepository repository;
    @Mock ShopCustomerRepository customerRepository;
    @Mock ShopOrderRepository orderRepository;
    @Mock BrandAccessUseCase brandAccess;

    ConversationLogQueryService service;

    @BeforeEach
    void setUp() {
        service = new ConversationLogQueryService(repository, customerRepository, orderRepository, brandAccess);
    }

    private static ShopCustomer customer() {
        return ShopCustomer.restore(55L, 1L, 7L, "01012345678", "홍길동", ShopCustomerType.GUEST, null, null, null,
            null, NOW, NOW);
    }

    private static ShopOrder order(String orderNo) {
        ShopOrder o = mock(ShopOrder.class);
        given(o.getOrderNo()).willReturn(orderNo);
        return o;
    }

    @Test
    void 목록은_고객_주문번호로_연결된_대화를_찾고_크기를_1에서_50으로_맞춘다() {
        given(customerRepository.findByIdAndBrandId(55L, 1L)).willReturn(Optional.of(customer()));
        List<ShopOrder> orders = List.of(order("S-1"), order("S-2"));
        given(orderRepository.findRecentByCustomer(1L, 55L, 100)).willReturn(orders);
        given(repository.searchByOrderNos(1L, List.of("S-1", "S-2"), 0, 50))
            .willReturn(ConversationSummaryPage.empty(0, 50));

        service.listForCustomer(ACTOR, 1L, 55L, -1, 500);

        verify(brandAccess).requireAccess(9L, ShopRole.BRAND_ADMIN, 7L, 1L);
        verify(repository).searchByOrderNos(1L, List.of("S-1", "S-2"), 0, 50);
    }

    @Test
    void 고객_주문이_없으면_대화를_찾지_않고_빈_목록이다() {
        given(customerRepository.findByIdAndBrandId(55L, 1L)).willReturn(Optional.of(customer()));
        given(orderRepository.findRecentByCustomer(1L, 55L, 100)).willReturn(List.of());

        ConversationSummaryPage page = service.listForCustomer(ACTOR, 1L, 55L, 0, 20);

        assertThat(page.total()).isZero();
        verify(repository, never()).searchByOrderNos(any(), any(), anyInt(), anyInt());
    }

    @Test
    void 다른_브랜드_고객이면_목록과_상세_모두_404() {
        given(customerRepository.findByIdAndBrandId(55L, 1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.listForCustomer(ACTOR, 1L, 55L, 0, 20))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.CUSTOMER_NOT_FOUND));
        assertThatThrownBy(() -> service.getForCustomer(ACTOR, 1L, 55L, CID))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.CUSTOMER_NOT_FOUND));
    }

    @Test
    void 브랜드_권한이_없으면_고객도_대화도_보지_않고_거부한다() {
        ShopBusinessException denied = new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED);
        willThrow(denied).given(brandAccess).requireAccess(9L, ShopRole.BRAND_ADMIN, 7L, 2L);

        assertThatThrownBy(() -> service.listForCustomer(ACTOR, 2L, 55L, 0, 20)).isSameAs(denied);
        assertThatThrownBy(() -> service.getForCustomer(ACTOR, 2L, 55L, CID)).isSameAs(denied);
        verify(customerRepository, never()).findByIdAndBrandId(any(), any());
        verify(repository, never()).findConversation(any(), any(), anyInt());
    }

    @Test
    void 그_고객_주문과_연결되지_않은_대화는_404() {
        given(customerRepository.findByIdAndBrandId(55L, 1L)).willReturn(Optional.of(customer()));
        List<ShopOrder> orders = List.of(order("S-1"));
        given(orderRepository.findRecentByCustomer(1L, 55L, 100)).willReturn(orders);
        given(repository.containsOrder(1L, CID, List.of("S-1"))).willReturn(false);

        assertThatThrownBy(() -> service.getForCustomer(ACTOR, 1L, 55L, CID))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.CONVERSATION_NOT_FOUND));
        verify(repository, never()).findConversation(any(), any(), anyInt());
    }

    @Test
    void 대화_ID가_UUID가_아니거나_고객_주문이_없으면_404() {
        given(customerRepository.findByIdAndBrandId(55L, 1L)).willReturn(Optional.of(customer()));
        given(orderRepository.findRecentByCustomer(1L, 55L, 100)).willReturn(List.of());

        assertThatThrownBy(() -> service.getForCustomer(ACTOR, 1L, 55L, "not-a-uuid"))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.CONVERSATION_NOT_FOUND));
        assertThatThrownBy(() -> service.getForCustomer(ACTOR, 1L, 55L, CID))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.CONVERSATION_NOT_FOUND));
        verify(repository, never()).containsOrder(any(), any(), any());
    }

    @Test
    void 고객_주문과_연결된_대화면_최대_500줄을_돌려준다() {
        given(customerRepository.findByIdAndBrandId(55L, 1L)).willReturn(Optional.of(customer()));
        List<ShopOrder> orders = List.of(order("S-1"));
        given(orderRepository.findRecentByCustomer(1L, 55L, 100)).willReturn(orders);
        given(repository.containsOrder(1L, CID, List.of("S-1"))).willReturn(true);
        ConversationLog line = new ConversationLog(1L, 1L, CID, "session:x", ConversationStage.HOME,
            ConversationRole.CUSTOMER, ConversationLogKind.MESSAGE, "부고 문자", null, null, NOW);
        given(repository.findConversation(1L, CID, 500)).willReturn(List.of(line));

        assertThat(service.getForCustomer(ACTOR, 1L, 55L, CID)).containsExactly(line);
    }
}
