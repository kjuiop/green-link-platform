package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.order.dto.OrderItemCommand;
import com.greenlink.core.application.order.dto.OrderResult;
import com.greenlink.core.application.order.dto.UpdateOrderCommand;
import com.greenlink.core.application.order.service.OrderItemPricer;
import com.greenlink.core.application.order.usecase.UpdateOrderUseCase;
import com.greenlink.core.application.shopservice.dto.ShopVendorCandidate;
import com.greenlink.core.domain.company.model.BusinessStatus;
import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.company.model.CompanyRegion;
import com.greenlink.core.domain.company.model.CompanyStatus;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.order.model.Order;
import com.greenlink.core.domain.order.model.OrderItem;
import com.greenlink.core.domain.order.model.OrderStatus;
import com.greenlink.core.domain.order.port.OrderItemRepository;
import com.greenlink.core.domain.order.port.OrderRepository;
import com.greenlink.core.domain.product.model.Product;
import com.greenlink.core.domain.product.port.ProductRepository;
import com.greenlink.core.domain.shopservice.model.ShopOrderLink;
import com.greenlink.core.domain.shopservice.port.ShopOrderLinkRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.shopservice.ShopServiceErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 거절된 shop 주문 다시 발주(#1072) — 주문 상태 변경이라 허용·거부·정상 회귀를 함께 본다. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShopOrderReassignServiceTest {

    @Mock ShopOrderLinkRepository linkRepository;
    @Mock OrderRepository orderRepository;
    @Mock OrderItemRepository orderItemRepository;
    @Mock ProductRepository productRepository;
    @Mock ShopVendorResolver vendorResolver;
    @Mock com.greenlink.core.domain.company.port.CompanyRepository companyRepository;
    @Mock UpdateOrderUseCase updateOrderUseCase;
    ShopOrderReassignService service;
    Order order;

    private static Company vendor(long id, String name, long fee) {
        return Company.of(id, null, name, "대표", "02", null, "서울", "", CompanyType.VENDOR, CompanyStatus.ACTIVE, true,
            null, null, null, null, null, BusinessStatus.OPEN, fee);
    }

    private static ShopVendorResolver.Vendor available(Company c, String sigungu) {
        return new ShopVendorResolver.Vendor(c, 100L + c.getId(), List.of(new CompanyRegion(1L, c.getId(), "서울", sigungu)));
    }

    private static Product product(long id, long companyId, Long baseId, long price) {
        return Product.of(id, companyId, baseId, "근조화환 " + id, price, null, null, 1, true, null, false, null);
    }

    @BeforeEach
    void setUp() {
        service = new ShopOrderReassignService(linkRepository,
            new ShopOrderingCompanyAllowlist((companyId, feature) -> Long.valueOf(7L).equals(companyId)),
            orderRepository, orderItemRepository, productRepository, vendorResolver,
            new OrderItemPricer(productRepository, companyRepository), updateOrderUseCase);

        order = mock(Order.class);
        given(order.getId()).willReturn(500L);
        given(order.getVendorCompanyId()).willReturn(4L);
        given(order.getStatus()).willReturn(OrderStatus.REJECTED);
        given(order.getTotalAmount()).willReturn(53_000L);
        given(order.getDeliveryDate()).willReturn("2026-12-26");
        given(order.getOrdererName()).willReturn("홍길동");
        given(linkRepository.findByExternalRef("S-1")).willReturn(Optional.of(ShopOrderLink.of(1L, "S-1", 500L, 7L)));
        given(orderRepository.findById(500L)).willReturn(Optional.of(order));
        given(orderRepository.findByIdForUpdate(500L)).willReturn(Optional.of(order));
        given(orderItemRepository.findAllByOrderId(500L)).willReturn(List.of(
            OrderItem.of(1L, 500L, 6L, "근조화환", 53_000, 1, 53_000, 0)));

        // 기본 상품 1: 지금 수주사 4(상품 6), 수주사 11(상품 8, 60,000), 수주사 1(상품 3, 45,000), 수주사 12(사용 안 함)
        given(productRepository.findByIdAndCompanyId(6L, 4L)).willReturn(Optional.of(product(6, 4, 1L, 50_000)));
        Product disabled = Product.of(9L, 12L, 1L, "근조화환 9", 40_000, null, null, 1, false, null, false, null);
        given(productRepository.findAllByBaseProductId(1L)).willReturn(List.of(
            product(6, 4, 1L, 50_000), product(8, 11, 1L, 60_000), product(3, 1, 1L, 45_000), disabled));
        given(productRepository.findByIdAndCompanyId(8L, 11L)).willReturn(Optional.of(product(8, 11, 1L, 60_000)));
        given(productRepository.findByIdAndCompanyId(3L, 1L)).willReturn(Optional.of(product(3, 1, 1L, 45_000)));
        given(companyRepository.findById(11L)).willReturn(Optional.of(vendor(11, "가게A", 3_000)));
        given(companyRepository.findById(1L)).willReturn(Optional.of(vendor(1, "가게B", 3_000)));
        given(vendorResolver.findAvailable(anyCollection())).willAnswer(inv -> {
            Collection<Long> ids = inv.getArgument(0);
            return List.of(available(vendor(11, "가게A", 3_000), "강남구"), available(vendor(1, "가게B", 3_000), "서초구"))
                .stream().filter(v -> ids.contains(v.company().getId())).toList();
        });
        given(vendorResolver.require(eq(11L), any(), any())).willReturn(available(vendor(11, "가게A", 3_000), "강남구"));
        given(updateOrderUseCase.updateOrder(eq(500L), any())).willReturn(mock(OrderResult.class));
    }

    @Test
    void 후보는_같은_기본_상품을_가진_지역_가능_수주사이고_지금_수주사와_사용_안_하는_상품은_뺀다() {
        List<ShopVendorCandidate> all = service.candidates("S-1", null, null);
        assertThat(all).extracting(ShopVendorCandidate::companyName).containsExactly("가게B", "가게A");
        assertThat(all).extracting(ShopVendorCandidate::totalAmount).containsExactly(48_000L, 63_000L);
        assertThat(all).extracting(ShopVendorCandidate::difference).containsExactly(-5_000L, 10_000L);

        assertThat(service.candidates("S-1", "서울", "강남구")).extracting(ShopVendorCandidate::companyName)
            .containsExactly("가게A");
    }

    @Test
    void 기본_상품이_없는_자체_상품_주문은_후보가_없다() {
        given(productRepository.findByIdAndCompanyId(6L, 4L)).willReturn(Optional.of(product(6, 4, null, 50_000)));
        assertThat(service.candidates("S-1", null, null)).isEmpty();
    }

    @Test
    void 거절된_주문은_그_수주사의_같은_상품으로_바꿔_수정_경로로_발주대기가_된다() {
        service.reassign("S-1", 11L, 63_000L, "서울", "강남구");

        ArgumentCaptor<UpdateOrderCommand> cmd = ArgumentCaptor.forClass(UpdateOrderCommand.class);
        verify(updateOrderUseCase).updateOrder(eq(500L), cmd.capture());
        assertThat(cmd.getValue().vendorId()).isEqualTo(111L);
        assertThat(cmd.getValue().items()).extracting(OrderItemCommand::productId).containsExactly(8L);
        assertThat(cmd.getValue().deliveryDate()).isEqualTo("2026-12-26");
        assertThat(cmd.getValue().ordererName()).isEqualTo("홍길동");
        verify(orderRepository).findByIdForUpdate(500L);
    }

    @Test
    void 거절이_아닌_주문은_다시_발주할_수_없다() {
        for (OrderStatus s : List.of(OrderStatus.PENDING, OrderStatus.ACCEPTED, OrderStatus.DELIVERED, OrderStatus.CANCELLED)) {
            given(order.getStatus()).willReturn(s);
            assertThatThrownBy(() -> service.reassign("S-1", 11L, 63_000L, null, null)).as(s.name())
                .isInstanceOfSatisfying(BusinessException.class,
                    e -> assertThat(e.getErrorCode()).isEqualTo(ShopServiceErrorCode.ORDER_NOT_REJECTED));
        }
        verify(updateOrderUseCase, never()).updateOrder(any(), any());
    }

    @Test
    void 본_금액과_지금_금액이_다르면_거부한다() {
        assertThatThrownBy(() -> service.reassign("S-1", 11L, 60_000L, null, null))
            .isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopServiceErrorCode.PRICE_CHANGED));
        verify(updateOrderUseCase, never()).updateOrder(any(), any());
    }

    @Test
    void 같은_수주사_다른_발주사_주문_없는_주문은_거부한다() {
        assertThatThrownBy(() -> service.reassign("S-1", 4L, 53_000L, null, null))
            .isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopServiceErrorCode.SAME_VENDOR));
        given(linkRepository.findByExternalRef("S-2")).willReturn(Optional.of(ShopOrderLink.of(2L, "S-2", 501L, 99L)));
        assertThatThrownBy(() -> service.reassign("S-2", 11L, 63_000L, null, null))
            .isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopServiceErrorCode.ORDER_NOT_FOUND));
        verify(updateOrderUseCase, never()).updateOrder(any(), any());
    }

    @Test
    void 그_수주사에_같은_상품이_없으면_거부한다() {
        given(vendorResolver.require(eq(12L), any(), any())).willReturn(available(vendor(12, "가게C", 3_000), "강남구"));
        assertThatThrownBy(() -> service.reassign("S-1", 12L, 43_000L, null, null))
            .isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopServiceErrorCode.VENDOR_PRODUCT_MISSING));
    }

    @Test
    void 포인트_부족은_수정_경로의_예외가_그대로_올라간다() {
        given(updateOrderUseCase.updateOrder(eq(500L), any())).willThrow(new BusinessException(
            com.greenlink.core.global.exception.point.PointErrorCode.INSUFFICIENT_POINT));
        assertThatThrownBy(() -> service.reassign("S-1", 11L, 63_000L, null, null))
            .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode().getCode()).isEqualTo("POINT_001"));
    }
}
