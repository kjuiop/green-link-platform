package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.order.dto.CreateOrderCommand;
import com.greenlink.core.application.order.dto.OrderResult;
import com.greenlink.core.application.order.service.OrderItemPricer;
import com.greenlink.core.application.order.usecase.CreateOrderUseCase;
import com.greenlink.core.application.shopservice.dto.PlaceShopOrderCommand;
import com.greenlink.core.application.shopservice.dto.ShopOrderResult;
import com.greenlink.core.domain.company.model.BusinessStatus;
import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.company.model.CompanyStatus;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.order.model.OrderItem;
import com.greenlink.core.domain.shopservice.model.ShopOrderLink;
import com.greenlink.core.domain.shopservice.port.ShopOrderLinkRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.point.PointErrorCode;
import com.greenlink.core.global.exception.shopservice.ShopServiceErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ShopOrderWriterTest {

    private static final Long ORDERING = 7L;
    private static final Long VENDOR_COMPANY = 1L;
    private static final Long VENDOR_ADMIN = 41L;

    @Mock ShopVendorResolver vendorResolver;
    @Mock OrderItemPricer orderItemPricer;
    @Mock CreateOrderUseCase createOrderUseCase;
    @Mock ShopOrderLinkRepository linkRepository;

    ShopOrderWriter writer;
    Company vendorCompany;

    @BeforeEach
    void setUp() {
        writer = new ShopOrderWriter(new ShopOrderingCompanyAllowlist((companyId, feature) -> Long.valueOf(7L).equals(companyId)), vendorResolver, orderItemPricer,
                createOrderUseCase, linkRepository);
        vendorCompany = Company.of(VENDOR_COMPANY, null, "가게", "대표", "02", null, "서울", "", CompanyType.VENDOR,
                CompanyStatus.ACTIVE, true, null, null, null, null, null, BusinessStatus.OPEN, 3000);
    }

    private PlaceShopOrderCommand command(Long orderingCompanyId, Long expectedTotal) {
        return new PlaceShopOrderCommand("shop-1", orderingCompanyId, VENDOR_COMPANY,
                List.of(new PlaceShopOrderCommand.Item(10L, 2)), expectedTotal, "서울특별시", "강남구",
                "2026-12-24", "TIME", "10", "00", null, "서울 강남구 1", "2층", "OPENING", "장소", "룸", "정보",
                "축 발전", "OO 드림", null, "주문자", "010-1111-1111", "받는분", "010-2222-2222",
                true, false, null, null, null, "메모");
    }

    private OrderResult orderResult() {
        OrderResult r = mock(OrderResult.class);
        given(r.id()).willReturn(500L);
        given(r.orderNumber()).willReturn("DF-1");
        given(r.status()).willReturn("PENDING");
        given(r.totalAmount()).willReturn(106000L);
        return r;
    }

    private void stubVendorAvailable() {
        given(vendorResolver.require(VENDOR_COMPANY, "서울특별시", "강남구"))
                .willReturn(new ShopVendorResolver.Vendor(vendorCompany, VENDOR_ADMIN, List.of()));
    }

    @Test
    void 정상_요청은_수주사_Admin_id로_발주를_만들고_link를_저장한다() {
        stubVendorAvailable();
        OrderResult order = orderResult();
        given(createOrderUseCase.createOrder(any(CreateOrderCommand.class))).willReturn(order);

        ShopOrderResult result = writer.create(command(ORDERING, null));

        assertThat(result.orderId()).isEqualTo(500L);
        assertThat(result.alreadyExisted()).isFalse();

        ArgumentCaptor<CreateOrderCommand> cmd = ArgumentCaptor.forClass(CreateOrderCommand.class);
        verify(createOrderUseCase).createOrder(cmd.capture());
        assertThat(cmd.getValue().vendorId()).isEqualTo(VENDOR_ADMIN);
        assertThat(cmd.getValue().orderingCompanyId()).isEqualTo(ORDERING);
        assertThat(cmd.getValue().items()).hasSize(1);
        assertThat(cmd.getValue().items().get(0).productId()).isEqualTo(10L);
        assertThat(cmd.getValue().items().get(0).quantity()).isEqualTo(2);

        ArgumentCaptor<ShopOrderLink> link = ArgumentCaptor.forClass(ShopOrderLink.class);
        verify(linkRepository).saveAndFlush(link.capture());
        assertThat(link.getValue().getExternalRef()).isEqualTo("shop-1");
        assertThat(link.getValue().getOrderId()).isEqualTo(500L);
        assertThat(link.getValue().getOrderingCompanyId()).isEqualTo(ORDERING);
    }

    private PlaceShopOrderCommand with(String eventType, String placeName, String ribbonLeft, String schedule,
                                       String hour, String recipientPhone) {
        return new PlaceShopOrderCommand("shop-1", ORDERING, VENDOR_COMPANY,
                List.of(new PlaceShopOrderCommand.Item(10L, 2)), null, "서울특별시", "강남구",
                "2026-12-24", "까지", "12", "00", null, "서울 강남구 1", null, eventType, placeName, null, null,
                ribbonLeft, "축 결혼", null, "주문자", "010-1111-1111", "받는분", recipientPhone,
                true, recipientPhone != null, schedule, hour, hour == null ? null : "00", null);
    }

    @Test
    void 온우림_발주_규칙_장소_보내는이_필수_결혼식은_예약발송_필수() {
        for (PlaceShopOrderCommand bad : List.of(
                with("장례식", " ", "OO 드림", "immediate", null, null),
                with("장례식", "장소", null, "immediate", null, null),
                with("결혼식", "장소", "OO 드림", "immediate", null, null),
                with("결혼식", "장소", "OO 드림", "scheduled", null, null))) {
            assertThatThrownBy(() -> writer.create(bad))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ShopServiceErrorCode.ORDER_RULE_VIOLATED);
        }
        verify(createOrderUseCase, never()).createOrder(any());
    }

    @Test
    void 결혼식_예약발송과_받는분_휴대폰_없는_주문은_그대로_넘긴다() {
        stubVendorAvailable();
        OrderResult order = orderResult();
        given(createOrderUseCase.createOrder(any(CreateOrderCommand.class))).willReturn(order);

        writer.create(with("결혼식", "가상웨딩홀", "OO 드림", "scheduled", "12", null));

        ArgumentCaptor<CreateOrderCommand> cmd = ArgumentCaptor.forClass(CreateOrderCommand.class);
        verify(createOrderUseCase).createOrder(cmd.capture());
        assertThat(cmd.getValue().messageSchedule()).isEqualTo("scheduled");
        assertThat(cmd.getValue().scheduledMessageHour()).isEqualTo("12");
        assertThat(cmd.getValue().recipientPhone()).isNull();
        assertThat(cmd.getValue().sendPhotoToRecipient()).isFalse();
    }

    @Test
    void 허용되지_않은_발주사는_거절되고_발주가_만들어지지_않는다() {
        assertThatThrownBy(() -> writer.create(command(99L, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ShopServiceErrorCode.ORDERING_COMPANY_NOT_ALLOWED));

        verify(createOrderUseCase, never()).createOrder(any());
        verify(linkRepository, never()).saveAndFlush(any());
    }

    @Test
    void 수주사_자격이_없으면_발주가_만들어지지_않는다() {
        given(vendorResolver.require(VENDOR_COMPANY, "서울특별시", "강남구"))
                .willThrow(new BusinessException(ShopServiceErrorCode.VENDOR_NOT_AVAILABLE));

        assertThatThrownBy(() -> writer.create(command(ORDERING, null))).isInstanceOf(BusinessException.class);

        verify(createOrderUseCase, never()).createOrder(any());
    }

    @Test
    void 기대_금액과_서버_계산_금액이_다르면_PRICE_CHANGED로_거절한다() {
        stubVendorAvailable();
        given(orderItemPricer.price(eqId(), anyList())).willReturn(new OrderItemPricer.Priced(
                List.of(OrderItem.create(10L, "상품", 53000, 2)), 6000));

        assertThatThrownBy(() -> writer.create(command(ORDERING, 100000L)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ShopServiceErrorCode.PRICE_CHANGED));

        verify(createOrderUseCase, never()).createOrder(any());
    }

    @Test
    void 기대_금액이_서버_계산_금액과_같으면_발주한다() {
        stubVendorAvailable();
        given(orderItemPricer.price(eqId(), anyList())).willReturn(new OrderItemPricer.Priced(
                List.of(OrderItem.create(10L, "상품", 53000, 2)), 6000));
        OrderResult order = orderResult();
        given(createOrderUseCase.createOrder(any(CreateOrderCommand.class))).willReturn(order);

        ShopOrderResult result = writer.create(command(ORDERING, 106000L));

        assertThat(result.totalAmount()).isEqualTo(106000L);
    }

    @Test
    void 예치금이_부족하면_예외가_전파되고_link는_저장되지_않는다() {
        stubVendorAvailable();
        given(createOrderUseCase.createOrder(any(CreateOrderCommand.class)))
                .willThrow(new BusinessException(PointErrorCode.INSUFFICIENT_POINT));

        assertThatThrownBy(() -> writer.create(command(ORDERING, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(PointErrorCode.INSUFFICIENT_POINT));

        verify(linkRepository, never()).saveAndFlush(any());
    }

    private static Long eqId() {
        return org.mockito.ArgumentMatchers.eq(VENDOR_COMPANY);
    }
}
