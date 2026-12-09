package com.greenlink.core.application.order.service;

import com.greenlink.core.application.order.dto.DuplicateCheckCommand;
import com.greenlink.core.application.order.dto.DuplicateOrderCandidate;
import com.greenlink.core.application.orderhistory.usecase.RecordOrderHistoryUseCase;
import com.greenlink.core.domain.order.model.Order;
import com.greenlink.core.domain.order.model.OrderSearchCondition;
import com.greenlink.core.domain.order.model.OrderStatus;
import com.greenlink.core.domain.order.port.OrderItemRepository;
import com.greenlink.core.domain.order.port.OrderRepository;
import com.greenlink.core.domain.orderhistory.model.OrderHistoryAction;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class DuplicateOrderServiceTest {

    private final OrderRepository orders = mock(OrderRepository.class);
    private final OrderItemRepository items = mock(OrderItemRepository.class);
    private final RecordOrderHistoryUseCase history = mock(RecordOrderHistoryUseCase.class);
    private final DuplicateOrderService service = new DuplicateOrderService(orders, items, history);

    private static Order order(long id, long companyId, OrderStatus status, String recipient, String place) {
        Order o = mock(Order.class);
        given(o.getId()).willReturn(id);
        given(o.getOrderNumber()).willReturn("DF-20261210-" + id);
        given(o.getOrderingCompanyId()).willReturn(companyId);
        given(o.getStatus()).willReturn(status);
        given(o.getDeliveryDate()).willReturn("2026-12-10");
        given(o.getRecipientName()).willReturn(recipient);
        given(o.getPlaceName()).willReturn(place);
        given(o.getProductName()).willReturn("근조 3단");
        given(o.getOrdererPhone()).willReturn("010-1111-2222");
        return o;
    }

    private static DuplicateCheckCommand cmd(Long companyId) {
        return new DuplicateCheckCommand(companyId, "2026-12-10", "010-1111-2222", "홍길동", null,
                "A장례식장", null, List.of(), List.of("근조 3단"), null);
    }

    @Test
    void 같은_발주사_같은_날_비슷한_주문을_일치_많은_순으로_돌려준다() {
        Order strong = order(1, 7, OrderStatus.PENDING, "홍길동", "A장례식장");   // 받는 분·주문자 전화·장소·상품
        Order weak = order(2, 7, OrderStatus.ACCEPTED, "홍길동", "B장례식장");     // 받는 분·주문자 전화·상품
        given(orders.search(any(OrderSearchCondition.class))).willReturn(List.of(weak, strong));
        given(items.findAllByOrderIds(any())).willReturn(Map.of());

        List<DuplicateOrderCandidate> result = service.check(cmd(7L));

        assertThat(result).extracting(DuplicateOrderCandidate::id).containsExactly(1L, 2L);
        assertThat(result.get(0).matched()).containsExactlyInAnyOrder("받는 분", "주문자 전화", "장소", "상품");
    }

    @Test
    void 다른_발주사_주문과_취소된_주문은_대상이_아니다() {
        Order other = order(3, 8, OrderStatus.PENDING, "홍길동", "A장례식장");
        Order cancelled = order(4, 7, OrderStatus.CANCELLED, "홍길동", "A장례식장");
        given(orders.search(any(OrderSearchCondition.class))).willReturn(List.of(other, cancelled));

        assertThat(service.check(cmd(7L))).isEmpty();
    }

    @Test
    void 검색은_같은_발주사_같은_배송일_삭제_제외로_한다() {
        given(orders.search(any(OrderSearchCondition.class))).willReturn(List.of());
        service.check(cmd(7L));
        ArgumentCaptor<OrderSearchCondition> c = ArgumentCaptor.forClass(OrderSearchCondition.class);
        verify(orders).search(c.capture());
        assertThat(c.getValue().orderingCompanyId()).isEqualTo(7L);
        assertThat(c.getValue().deliveryDateFrom()).isEqualTo("2026-12-10");
        assertThat(c.getValue().deliveryDateTo()).isEqualTo("2026-12-10");
        assertThat(c.getValue().deleted()).isFalse();
    }

    @Test
    void 발주사나_배송일이_없으면_비교하지_않는다() {
        assertThat(service.check(cmd(null))).isEmpty();
        assertThat(service.check(new DuplicateCheckCommand(7L, " ", null, "홍길동", null, null, null, null, null, null))).isEmpty();
        verifyNoInteractions(orders);
    }

    @Test
    void 경고를_보고_등록하면_이력에_남기고_없으면_남기지_않는다() {
        service.recordIgnoredWarning(10L, List.of("DF-20261210-1", "DF-20261210-2"));
        verify(history).record(eq(10L), eq(OrderHistoryAction.CREATED),
                eq("비슷한 주문 경고 확인 후 등록 (비슷한 주문: DF-20261210-1, DF-20261210-2)"));

        service.recordIgnoredWarning(11L, List.of());
        service.recordIgnoredWarning(12L, null);
        verify(history, never()).record(eq(11L), any(), anyString());
        verify(history, never()).record(eq(12L), any(), anyString());
    }
}
