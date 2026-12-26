package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.order.dto.OrderItemCommand;
import com.greenlink.core.application.order.dto.OrderResult;
import com.greenlink.core.application.order.dto.UpdateOrderCommand;
import com.greenlink.core.application.order.usecase.UpdateOrderUseCase;
import com.greenlink.core.domain.order.model.Order;
import com.greenlink.core.domain.order.model.OrderItem;
import com.greenlink.core.domain.order.model.OrderStatus;
import com.greenlink.core.domain.order.port.OrderItemRepository;
import com.greenlink.core.domain.order.port.OrderRepository;
import com.greenlink.core.domain.shopservice.model.ShopOrderLink;
import com.greenlink.core.domain.shopservice.port.ShopOrderLinkRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.shopservice.ShopServiceErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** shop 배송지 수정 반영(#1196) — 주문 수정이라 허용·거부·정상 회귀를 함께 본다. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShopOrderDeliveryServiceTest {

    @Mock ShopOrderLinkRepository linkRepository;
    @Mock OrderRepository orderRepository;
    @Mock OrderItemRepository orderItemRepository;
    @Mock UpdateOrderUseCase updateOrderUseCase;
    @Mock com.greenlink.core.domain.admin.port.AdminRepository adminRepository;
    ShopOrderDeliveryService service;
    Order order;

    @BeforeEach
    void setUp() {
        service = new ShopOrderDeliveryService(linkRepository,
            new ShopOrderingCompanyAllowlist((companyId, feature) -> Long.valueOf(7L).equals(companyId)),
            orderRepository, orderItemRepository, updateOrderUseCase, adminRepository);
        order = mock(Order.class);
        given(order.getId()).willReturn(500L);
        given(order.getVendorId()).willReturn(104L);
        given(order.getStatus()).willReturn(OrderStatus.ACCEPTED);
        given(order.getAddress()).willReturn("서울 강남구 테헤란로 1");
        given(order.getPlaceName()).willReturn("");
        given(order.getRibbonRight()).willReturn("삼가 고인의 명복을 빕니다");
        given(order.getDeliveryDate()).willReturn("2026-12-27");
        given(linkRepository.findByExternalRef("S-1")).willReturn(Optional.of(ShopOrderLink.of(1L, "S-1", 500L, 7L)));
        given(orderRepository.findByIdForUpdate(500L)).willReturn(Optional.of(order));
        given(orderItemRepository.findAllByOrderId(500L)).willReturn(List.of(
            OrderItem.of(1L, 500L, 17L, "근조화환 3단", 63_000, 1, 63_000, 0)));
        OrderResult result = mock(OrderResult.class);
        given(updateOrderUseCase.updateOrder(eq(500L), any())).willReturn(result);
    }

    @Test
    void 배송지와_빈소만_바꾸고_상품_수주업체_나머지는_그대로_수정_경로로_넘긴다() {
        service.updateDelivery("S-1", "서울 서초구 강남성모병원", "3호실", null, null);

        ArgumentCaptor<UpdateOrderCommand> cmd = ArgumentCaptor.forClass(UpdateOrderCommand.class);
        verify(updateOrderUseCase).updateOrder(eq(500L), cmd.capture());
        UpdateOrderCommand c = cmd.getValue();
        assertThat(c.address()).isEqualTo("서울 서초구 강남성모병원");
        assertThat(c.addressDetail()).isEqualTo("3호실");
        assertThat(c.placeName()).isEmpty();
        assertThat(c.vendorId()).isEqualTo(104L);
        assertThat(c.items()).extracting(OrderItemCommand::productId, OrderItemCommand::quantity)
            .containsExactly(org.assertj.core.groups.Tuple.tuple(17L, 1));
        assertThat(c.ribbonRight()).isEqualTo("삼가 고인의 명복을 빕니다");
        assertThat(c.deliveryDate()).isEqualTo("2026-12-27");
    }

    @Test
    void 장소명을_보내면_그_값으로_바꾼다() {
        service.updateDelivery("S-1", "서울 서초구 강남성모병원", null, "", null);
        ArgumentCaptor<UpdateOrderCommand> cmd = ArgumentCaptor.forClass(UpdateOrderCommand.class);
        verify(updateOrderUseCase).updateOrder(eq(500L), cmd.capture());
        assertThat(cmd.getValue().placeName()).isEmpty();
        assertThat(cmd.getValue().addressDetail()).isNull();
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"PENDING", "ACCEPTED", "REJECTED"})
    void 배송완료_취소_전에는_고칠_수_있다(OrderStatus status) {
        given(order.getStatus()).willReturn(status);
        service.updateDelivery("S-1", "서울 서초구 강남성모병원", null, null, null);
        verify(updateOrderUseCase).updateOrder(eq(500L), any());
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"DELIVERED", "CANCELLED"})
    void 배송완료_취소된_주문은_거절하고_아무것도_바꾸지_않는다(OrderStatus status) {
        given(order.getStatus()).willReturn(status);
        assertThatThrownBy(() -> service.updateDelivery("S-1", "서울 서초구 강남성모병원", null, null, null))
            .isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopServiceErrorCode.ORDER_NOT_EDITABLE));
        verify(updateOrderUseCase, never()).updateOrder(anyLong(), any());
    }

    @Test
    void 허용되지_않은_발주사_주문은_없는_주문처럼() {
        given(linkRepository.findByExternalRef("S-1")).willReturn(Optional.of(ShopOrderLink.of(1L, "S-1", 500L, 8L)));
        assertThatThrownBy(() -> service.updateDelivery("S-1", "서울", null, null, null))
            .isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopServiceErrorCode.ORDER_NOT_FOUND));
        verify(updateOrderUseCase, never()).updateOrder(anyLong(), any());
    }

    private com.greenlink.core.domain.admin.model.Admin admin(Long id, Long companyId, boolean superAdmin) {
        com.greenlink.core.domain.admin.model.Admin a = mock(com.greenlink.core.domain.admin.model.Admin.class);
        given(a.getId()).willReturn(id);
        given(a.getCompanyId()).willReturn(companyId);
        given(a.isSuperAdmin()).willReturn(superAdmin);
        given(adminRepository.findById(id)).willReturn(Optional.of(a));
        return a;
    }

    /** 수정 경로가 돌 때 이력 작업자 범위를 잡아 둔다 */
    private java.util.concurrent.atomic.AtomicReference<com.greenlink.core.application.orderhistory.OrderActorContext.Actor> captureActor() {
        var seen = new java.util.concurrent.atomic.AtomicReference<com.greenlink.core.application.orderhistory.OrderActorContext.Actor>();
        given(updateOrderUseCase.updateOrder(eq(500L), any())).willAnswer(inv -> {
            seen.set(com.greenlink.core.application.orderhistory.OrderActorContext.current());
            return mock(OrderResult.class);
        });
        return seen;
    }

    @Test
    void 발주사_소속_담당자는_이력_작업자로_샵어드민_표시와_함께_남기고_끝나면_범위를_지운다() {
        admin(21L, 7L, false);
        var seen = captureActor();
        service.updateDelivery("S-1", "서울 서초구", null, "", 21L);
        assertThat(seen.get().adminId()).isEqualTo(21L);
        assertThat(seen.get().note()).isEqualTo("샵어드민에서 수정");
        assertThat(com.greenlink.core.application.orderhistory.OrderActorContext.current()).isNull();
    }

    @Test
    void 슈퍼관리자도_작업자로_남는다() {
        admin(1L, 99L, true);
        var seen = captureActor();
        service.updateDelivery("S-1", "서울 서초구", null, "", 1L);
        assertThat(seen.get().adminId()).isEqualTo(1L);
    }

    @Test
    void 다른_회사_계정이나_없는_계정은_작업자_없이_표시만_남기고_수정은_막지_않는다() {
        admin(31L, 8L, false);
        var seen = captureActor();
        service.updateDelivery("S-1", "서울 서초구", null, "", 31L);
        assertThat(seen.get().adminId()).isNull();
        assertThat(seen.get().note()).isEqualTo("샵어드민에서 수정");

        service.updateDelivery("S-1", "서울 서초구", null, "", 404L);
        assertThat(seen.get().adminId()).isNull();
        service.updateDelivery("S-1", "서울 서초구", null, "", null);
        assertThat(seen.get().adminId()).isNull();
    }
}
