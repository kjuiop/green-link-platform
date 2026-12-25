package com.greenlink.shopcore.application.order;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.dto.IntakeCustomerOption;
import com.greenlink.shopcore.application.order.dto.IntakeProductOption;
import com.greenlink.shopcore.application.order.service.ShopOrderIntakeLookupService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerPage;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ShopOrderIntakeLookupServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 15, 0);
    private static final ManagementActor BRAND_ADMIN = new ManagementActor(11L, 7L, ShopRole.BRAND_ADMIN);

    @Mock BrandAccessUseCase brandAccess;
    @Mock ShopCustomerRepository customerRepository;
    @Mock BrandSaleSettingRepository saleSettingRepository;
    @Mock com.greenlink.shopcore.domain.order.port.ShopOrderRepository orderRepository;
    @Mock com.greenlink.shopcore.domain.ownproduct.port.OwnProductRepository ownProductRepository;
    @Mock com.greenlink.shopcore.application.ownproduct.port.ProductPhotoStorage photoStorage;
    @Mock com.greenlink.shopcore.application.customer.service.CustomerSenderQuery senderQuery;
    ShopOrderIntakeLookupService service;

    @BeforeEach
    void setUp() {
        service = new ShopOrderIntakeLookupService(brandAccess, customerRepository, saleSettingRepository,
            orderRepository, ownProductRepository, photoStorage, senderQuery);
    }

    private static BrandSaleSetting setting(long id, String name, String category, String vendor, boolean displayed,
                                            boolean enabled, boolean deleted) {
        return BrandSaleSetting.of(id, 1L, 100 + id, 4L, 70000L, displayed, vendor, name, category, 0, null, 53000,
            enabled, deleted, true, true, NOW);
    }

    @Test
    void 고객은_두_글자부터_이름_전화로_찾고_필요한_값만_준다() {
        ShopCustomer c = ShopCustomer.restore(5L, 1L, 7L, "01012345678", "한빛건설", com.greenlink.shopcore.domain.customer.model.ShopCustomerType.GUEST, null, null, null, null, NOW, NOW);
        given(customerRepository.search(1L, "1234", null, 0, 10)).willReturn(new ShopCustomerPage(List.of(c), 1, 0, 10));

        List<IntakeCustomerOption> found = service.customers(BRAND_ADMIN, 1L, " 1234 ");

        assertThat(found).containsExactly(new IntakeCustomerOption(5L, "한빛건설", "01012345678", "GUEST", NOW, "PERSONAL", null));
        verify(brandAccess).requireAccess(11L, ShopRole.BRAND_ADMIN, 7L, 1L);
        assertThat(service.customers(BRAND_ADMIN, 1L, "한")).isEmpty();
        assertThat(service.customers(BRAND_ADMIN, 1L, null)).isEmpty();
    }

    @Test
    void 상품은_삭제_비활성을_빼고_숨긴_상품도_주되_노출_상품이_먼저다() {
        given(saleSettingRepository.findAllByBrandId(1L)).willReturn(List.of(
            setting(1, "근조 3단", "근조화환", "가게A", false, true, false),
            setting(2, "근조 대품", "근조화환", "가게B", true, true, false),
            setting(3, "근조 삭제", "근조화환", "가게A", true, true, true),
            setting(4, "근조 비활성", "근조화환", "가게A", true, false, false),
            setting(5, "축하 3단", "축하화환", "가게A", true, true, false)));

        List<IntakeProductOption> all = service.products(BRAND_ADMIN, 1L, "근조");

        assertThat(all).extracting(IntakeProductOption::saleSettingId).containsExactly(2L, 1L);
        assertThat(all.get(1).displayed()).isFalse();
        assertThat(all.get(0).onurimPrice()).isEqualTo(53000);
        // 수주사 이름·분류로도 찾는다
        assertThat(service.products(BRAND_ADMIN, 1L, "가게b")).extracting(IntakeProductOption::saleSettingId).containsExactly(2L);
        assertThat(service.products(BRAND_ADMIN, 1L, "축하화환")).extracting(IntakeProductOption::saleSettingId).containsExactly(5L);
    }

    @Test
    void 상품은_최대_30개() {
        given(saleSettingRepository.findAllByBrandId(1L)).willReturn(IntStream.rangeClosed(1, 40)
            .mapToObj(i -> setting(i, "상품" + i, null, "가게", true, true, false)).toList());
        assertThat(service.products(BRAND_ADMIN, 1L, "")).hasSize(30);
    }

    @Test
    void 브랜드_권한이_없으면_조회하지_않는다() {
        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED))
            .given(brandAccess).requireAccess(11L, ShopRole.BRAND_ADMIN, 7L, 2L);

        assertThatThrownBy(() -> service.customers(BRAND_ADMIN, 2L, "한빛")).isInstanceOf(ShopBusinessException.class);
        assertThatThrownBy(() -> service.products(BRAND_ADMIN, 2L, "근조")).isInstanceOf(ShopBusinessException.class);
        verify(customerRepository, never()).search(anyLong(), any(), any(), anyInt(), anyInt());
        verify(saleSettingRepository, never()).findAllByBrandId(any());
    }

    // ---- 고객 거래 정보(#1097) ----

    private static com.greenlink.shopcore.domain.order.model.ShopOrder order(long id, int items) {
        var o = org.mockito.Mockito.mock(com.greenlink.shopcore.domain.order.model.ShopOrder.class,
            org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        given(o.getId()).willReturn(id);
        given(o.getOrderNo()).willReturn("S-" + id);
        given(o.getCreatedAt()).willReturn(NOW.minusDays(id));
        given(o.getStatus()).willReturn(com.greenlink.shopcore.domain.order.model.ShopOrderStatus.NOT_DISPATCHED);
        given(o.getOrderStatus()).willReturn(com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus.RECEIVED);
        given(o.getTotalAmount()).willReturn(70000L * items);
        var details = org.mockito.Mockito.mock(com.greenlink.shopcore.domain.order.model.ShopOrderDetails.class);
        given(o.getDetails()).willReturn(details);
        given(o.getItems()).willReturn(IntStream.range(0, items)
            .mapToObj(i -> com.greenlink.shopcore.domain.order.model.ShopOrderItem.direct("근조 " + i, null, 1, 70000L))
            .toList());
        return o;
    }

    @Test
    void 고객_거래_정보는_결제조건_메모_최근_10건과_최근_판매가를_준다() {
        ShopCustomer c = ShopCustomer.restore(5L, 1L, 7L, "025551234", "한빛건설",
                com.greenlink.shopcore.domain.customer.model.ShopCustomerType.GUEST, "리본 확인", null, null, null, NOW, NOW)
            .withProfile(com.greenlink.shopcore.domain.customer.model.CustomerProfile.basic(
                com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment.BUSINESS, "한빛건설(주)", null, null,
                null, com.greenlink.shopcore.domain.order.model.PaymentTerms.MONTHLY), 9L, null, NOW);
        given(customerRepository.findByIdAndBrandId(5L, 1L)).willReturn(java.util.Optional.of(c));
        List<com.greenlink.shopcore.domain.order.model.ShopOrder> orders = new java.util.ArrayList<>();
        orders.add(order(1L, 2));
        for (long i = 2; i <= 12; i++) orders.add(order(i, 1));
        given(orderRepository.findRecentByCustomer(1L, 5L, 50)).willReturn(orders);

        var ctx = service.customerContext(BRAND_ADMIN, 1L, 5L);

        assertThat(ctx.segment()).isEqualTo("BUSINESS");
        assertThat(ctx.companyName()).isEqualTo("한빛건설(주)");
        assertThat(ctx.paymentTerms()).isEqualTo(com.greenlink.shopcore.domain.order.model.PaymentTerms.MONTHLY);
        assertThat(ctx.memo()).isEqualTo("리본 확인");
        assertThat(ctx.recentOrders()).hasSize(10);
        assertThat(ctx.recentOrders().get(0).itemSummary()).isEqualTo("근조 0 외 1건");
        assertThat(ctx.recentOrders().get(0).orderStatus()).isEqualTo("RECEIVED");
        assertThat(ctx.recentPrices()).extracting(p -> p.name()).containsExactly("근조 0", "근조 1");
        verify(brandAccess).requireAccess(11L, ShopRole.BRAND_ADMIN, 7L, 1L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void 주문자_추천은_이미_읽은_최근_주문의_주문자를_최근_순으로_넘긴다() {
        ShopCustomer c = ShopCustomer.restore(5L, 1L, 7L, "025551234", "한빛건설",
            com.greenlink.shopcore.domain.customer.model.ShopCustomerType.MEMBER, null, null, null, null, NOW, NOW);
        given(customerRepository.findByIdAndBrandId(5L, 1L)).willReturn(java.util.Optional.of(c));
        var o1 = order(1L, 1);
        given(o1.getDetails().ordererName()).willReturn("김대리");
        given(o1.getDetails().ordererPhone()).willReturn("01011112222");
        var o2 = order(2L, 1);
        given(o2.getDetails().ordererName()).willReturn("박과장");
        given(o2.getDetails().ordererPhone()).willReturn("01033334444");
        given(orderRepository.findRecentByCustomer(1L, 5L, 50)).willReturn(List.of(o1, o2));
        var suggestion = new com.greenlink.shopcore.domain.customer.model.SenderSuggestion("김대리", "01011112222",
            com.greenlink.shopcore.domain.customer.model.SenderSuggestion.Source.ORDER);
        given(senderQuery.forCustomer(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.eq(5L),
            any(List.class))).willReturn(List.of(suggestion));

        var ctx = service.customerContext(BRAND_ADMIN, 1L, 5L);

        assertThat(ctx.senders()).containsExactly(suggestion);
        var captor = org.mockito.ArgumentCaptor.forClass(List.class);
        verify(senderQuery).forCustomer(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.eq(5L),
            captor.capture());
        assertThat((List<com.greenlink.shopcore.domain.order.model.OrdererRecord>) captor.getValue())
            .extracting(r -> r.name() + ":" + r.phone()).containsExactly("김대리:01011112222", "박과장:01033334444");
        // 주문을 다시 읽지 않는다
        verify(orderRepository, never()).findRecentOrderers(anyLong(), anyLong(), anyInt());
    }

    @Test
    void 다른_브랜드_고객이거나_브랜드_권한이_없으면_거부한다() {
        given(customerRepository.findByIdAndBrandId(5L, 1L)).willReturn(java.util.Optional.empty());
        assertThatThrownBy(() -> service.customerContext(BRAND_ADMIN, 1L, 5L))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.CUSTOMER_NOT_FOUND));

        ShopBusinessException denied = new ShopBusinessException(ShopErrorCode.ACCESS_MANAGE_FORBIDDEN);
        willThrow(denied).given(brandAccess).requireAccess(11L, ShopRole.BRAND_ADMIN, 7L, 2L);
        assertThatThrownBy(() -> service.customerContext(BRAND_ADMIN, 2L, 5L)).isSameAs(denied);
        verify(orderRepository, never()).findRecentByCustomer(anyLong(), anyLong(), anyInt());
    }

    @Test
    void 자체_상품은_사용_중인_것만_검색어로_찾아_최대_30개() {
        var p = com.greenlink.shopcore.domain.ownproduct.model.OwnProduct.restore(9L, 1L, "W-01", "자체 근조 3단",
            com.greenlink.shopcore.domain.ownproduct.model.OwnProductCategory.FUNERAL_WREATH, "특대", 120000L, 80000L,
            null, true, NOW, NOW, null, "shop/own-products/1/a.jpg");
        given(photoStorage.urlOf("shop/own-products/1/a.jpg")).willReturn("https://b/a.jpg");
        given(ownProductRepository.search(1L,
            new com.greenlink.shopcore.domain.ownproduct.model.OwnProductFilter(null, null, true, "근조"), 0, 30))
            .willReturn(new com.greenlink.shopcore.domain.ownproduct.model.OwnProductPage(List.of(p), 1, 0, 30));
        given(ownProductRepository.search(1L,
            new com.greenlink.shopcore.domain.ownproduct.model.OwnProductFilter(null, null, true, null), 0, 30))
            .willReturn(new com.greenlink.shopcore.domain.ownproduct.model.OwnProductPage(List.of(), 0, 0, 30));

        assertThat(service.ownProducts(BRAND_ADMIN, 1L, " 근조 ")).containsExactly(
            new com.greenlink.shopcore.application.order.dto.IntakeOwnProductOption(9L, "W-01", "자체 근조 3단", "근조화환",
                "특대", 120000L, "https://b/a.jpg"));
        assertThat(service.ownProducts(BRAND_ADMIN, 1L, null)).isEmpty();
        verify(brandAccess, org.mockito.Mockito.times(2)).requireAccess(11L, ShopRole.BRAND_ADMIN, 7L, 1L);
    }
}
