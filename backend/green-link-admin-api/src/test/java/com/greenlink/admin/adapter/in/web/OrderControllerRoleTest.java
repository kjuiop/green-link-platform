package com.greenlink.admin.adapter.in.web;

import com.greenlink.core.application.common.dto.PageResult;
import com.greenlink.core.application.order.dto.OrderAmountPreview;
import com.greenlink.core.application.order.dto.OrderResult;
import com.greenlink.core.application.order.usecase.CreateOrderIdempotentlyUseCase;
import com.greenlink.core.application.order.usecase.CheckDuplicateOrderUseCase;
import com.greenlink.core.application.order.usecase.DeleteOrderUseCase;
import com.greenlink.core.application.order.usecase.GetOrderUseCase;
import com.greenlink.core.application.order.usecase.GetOrdersUseCase;
import com.greenlink.core.application.order.usecase.PreviewOrderAmountUseCase;
import com.greenlink.core.application.order.usecase.UpdateOrderStatusUseCase;
import com.greenlink.core.application.order.usecase.UpdateOrderUseCase;
import com.greenlink.core.application.orderhistory.dto.OrderHistoryResult;
import com.greenlink.core.application.orderhistory.usecase.GetOrderHistoryUseCase;
import com.greenlink.core.application.orderpriceadjustment.dto.PriceAdjustmentResult;
import com.greenlink.core.application.orderpriceadjustment.usecase.DecidePriceAdjustmentUseCase;
import com.greenlink.core.application.orderpriceadjustment.usecase.GetPriceAdjustmentsUseCase;
import com.greenlink.core.application.orderpriceadjustment.usecase.RequestPriceAdjustmentUseCase;
import com.greenlink.core.application.sms.usecase.SendDeliveryAlimtalkUseCase;
import com.greenlink.core.application.sms.usecase.SendDeliveryMmsUseCase;
import com.greenlink.core.application.auth.AdminAuthorities;
import com.greenlink.core.domain.admin.model.AdminRole;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.order.model.OrderSearchCondition;
import com.greenlink.core.domain.orderhistory.model.OrderHistoryAction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrderControllerRoleTest {

    private static final Long ADMIN_ID = 41L;
    private static final Long COMPANY_ID = 7L;

    private GetOrdersUseCase getOrders;
    private GetOrderUseCase getOrder;
    private UpdateOrderUseCase updateOrder;
    private GetOrderHistoryUseCase getHistory;
    private GetPriceAdjustmentsUseCase getAdjustments;
    private PreviewOrderAmountUseCase previewAmount;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        getOrders = mock(GetOrdersUseCase.class);
        getOrder = mock(GetOrderUseCase.class);
        updateOrder = mock(UpdateOrderUseCase.class);
        getHistory = mock(GetOrderHistoryUseCase.class);
        getAdjustments = mock(GetPriceAdjustmentsUseCase.class);
        previewAmount = mock(PreviewOrderAmountUseCase.class);
        PageResult<OrderResult> empty = new PageResult<>(List.of(), 0, 20, 0, 0, 0L);
        when(getOrders.getOrdersPaged(any(), any())).thenReturn(empty);
        when(getOrders.getVendorOrdersPaged(any(), any())).thenReturn(empty);

        OrderController controller = new OrderController(getOrders, getOrder, mock(CreateOrderIdempotentlyUseCase.class),
            updateOrder, mock(UpdateOrderStatusUseCase.class), mock(DeleteOrderUseCase.class),
            getHistory, mock(SendDeliveryMmsUseCase.class), mock(SendDeliveryAlimtalkUseCase.class),
            mock(RequestPriceAdjustmentUseCase.class), mock(DecidePriceAdjustmentUseCase.class),
            getAdjustments, previewAmount, mock(CheckDuplicateOrderUseCase.class));
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    private static UsernamePasswordAuthenticationToken partner(CompanyType type) {
        var authorities = AdminAuthorities.from(AdminRole.PARTNER_ADMIN, type).stream()
            .map(a -> new SimpleGrantedAuthority("ROLE_" + a)).toList();
        var auth = new UsernamePasswordAuthenticationToken(String.valueOf(ADMIN_ID), null, authorities);
        auth.setDetails(COMPANY_ID);
        return auth;
    }

    private static UsernamePasswordAuthenticationToken superAdmin() {
        var authorities = AdminAuthorities.from(AdminRole.SUPER_ADMIN, null).stream()
            .map(a -> new SimpleGrantedAuthority("ROLE_" + a)).toList();
        return new UsernamePasswordAuthenticationToken("1", null, authorities);
    }

    private OrderSearchCondition captureOrderingCondition() {
        ArgumentCaptor<OrderSearchCondition> captor = ArgumentCaptor.forClass(OrderSearchCondition.class);
        verify(getOrders).getOrdersPaged(captor.capture(), any(Pageable.class));
        return captor.getValue();
    }

    private OrderSearchCondition captureVendorCondition() {
        ArgumentCaptor<OrderSearchCondition> captor = ArgumentCaptor.forClass(OrderSearchCondition.class);
        verify(getOrders).getVendorOrdersPaged(captor.capture(), any(Pageable.class));
        return captor.getValue();
    }

    @Test
    void 발주사_목록은_회사_기준_발주_조회() throws Exception {
        mvc.perform(get("/api/orders").principal(partner(CompanyType.ORDERING))).andExpect(status().isOk());

        OrderSearchCondition c = captureOrderingCondition();
        assertThat(c.orderingCompanyId()).isEqualTo(COMPANY_ID);
        assertThat(c.vendorId()).isNull();
        verify(getOrders, never()).getVendorOrdersPaged(any(), any());
    }

    @Test
    void 수주사_목록은_본인_기준_수주_조회이고_view_ORDERING을_무시한다() throws Exception {
        mvc.perform(get("/api/orders").param("view", "ORDERING").principal(partner(CompanyType.VENDOR)))
            .andExpect(status().isOk());

        assertThat(captureVendorCondition().vendorId()).isEqualTo(ADMIN_ID);
        verify(getOrders, never()).getOrdersPaged(any(), any());
    }

    @Test
    void 수발주사는_view_ORDERING이면_회사_기준_발주_조회() throws Exception {
        mvc.perform(get("/api/orders").param("view", "ORDERING").principal(partner(CompanyType.BOTH)))
            .andExpect(status().isOk());

        OrderSearchCondition c = captureOrderingCondition();
        assertThat(c.orderingCompanyId()).isEqualTo(COMPANY_ID);
        assertThat(c.vendorId()).isNull();
        verify(getOrders, never()).getVendorOrdersPaged(any(), any());
    }

    @Test
    void 수발주사는_view가_없으면_수주_조회() throws Exception {
        mvc.perform(get("/api/orders").principal(partner(CompanyType.BOTH))).andExpect(status().isOk());

        assertThat(captureVendorCondition().vendorId()).isEqualTo(ADMIN_ID);
        verify(getOrders, never()).getOrdersPaged(any(), any());
    }

    @Test
    void 수발주사는_view_VENDOR이면_수주_조회() throws Exception {
        mvc.perform(get("/api/orders").param("view", "VENDOR").principal(partner(CompanyType.BOTH)))
            .andExpect(status().isOk());

        assertThat(captureVendorCondition().vendorId()).isEqualTo(ADMIN_ID);
    }

    private static final String UPDATE_BODY =
        "{\"vendorId\":1,\"deliveryDate\":\"2026-12-01\",\"deliveryTimeType\":\"ANY\","
        + "\"ordererName\":\"홍길동\",\"ordererPhone\":\"010-1111-2222\","
        + "\"sendPhotoToOrderer\":false,\"sendPhotoToRecipient\":false}";

    @Test
    void 수주사_전용_계정은_주문_수정이_금지된다() throws Exception {
        mvc.perform(put("/api/orders/5").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY)
                .principal(partner(CompanyType.VENDOR)))
            .andExpect(status().isForbidden());
        verify(updateOrder, never()).updateOrder(anyLong(), any());
    }

    @Test
    void 수발주사도_다른_회사_주문은_수정할_수_없다() throws Exception {
        when(getOrder.getOrder(5L)).thenReturn(order(ADMIN_ID, 999L));

        mvc.perform(put("/api/orders/5").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY)
                .principal(partner(CompanyType.BOTH)))
            .andExpect(status().isForbidden());
        verify(updateOrder, never()).updateOrder(anyLong(), any());
    }

    @Test
    void 수발주사가_수주받은_주문이면_수주사_관점으로_조회한다() throws Exception {
        when(getOrder.getOrder(anyLong(), anyBoolean())).thenReturn(order(ADMIN_ID, 999L));

        mvc.perform(get("/api/orders/5").principal(partner(CompanyType.BOTH)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amount").value(7000))
            .andExpect(jsonPath("$.vendorFee").doesNotExist());
    }

    @Test
    void 수발주사가_발주한_주문이면_발주사_관점으로_조회한다() throws Exception {
        when(getOrder.getOrder(anyLong(), anyBoolean())).thenReturn(order(555L, COMPANY_ID));

        mvc.perform(get("/api/orders/5").principal(partner(CompanyType.BOTH)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amount").value(10000));
    }

    @Test
    void 수주사_전용_계정은_수주사_관점으로_조회한다() throws Exception {
        when(getOrder.getOrder(anyLong(), anyBoolean())).thenReturn(order(ADMIN_ID, 999L));

        mvc.perform(get("/api/orders/5").principal(partner(CompanyType.VENDOR)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amount").value(7000));
    }

    @Test
    void 슈퍼관리자는_view_VENDOR_목록에서_수주사_시점_조회이고_수주사로_제한되지_않는다() throws Exception {
        mvc.perform(get("/api/orders").param("view", "VENDOR").principal(superAdmin())).andExpect(status().isOk());

        assertThat(captureVendorCondition().vendorId()).isNull();
        verify(getOrders, never()).getOrdersPaged(any(), any());
    }

    @Test
    void 슈퍼관리자는_view가_없으면_발주_시점_목록() throws Exception {
        mvc.perform(get("/api/orders").principal(superAdmin())).andExpect(status().isOk());

        captureOrderingCondition();
        verify(getOrders, never()).getVendorOrdersPaged(any(), any());
    }

    @Test
    void 슈퍼관리자_view_VENDOR_상세는_수수료를_제외한_금액이고_전화번호는_마스킹하지_않는다() throws Exception {
        when(getOrder.getOrder(anyLong(), anyBoolean())).thenReturn(order(ADMIN_ID, 999L));

        mvc.perform(get("/api/orders/5").param("view", "VENDOR").principal(superAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amount").value(7000))
            .andExpect(jsonPath("$.totalAmount").value(7000))
            .andExpect(jsonPath("$.vendorFee").doesNotExist())
            .andExpect(jsonPath("$.ordererPhone").value("010-1111-2222"));
    }

    @Test
    void 슈퍼관리자_view_없는_상세는_수수료를_포함한_금액() throws Exception {
        when(getOrder.getOrder(anyLong(), anyBoolean())).thenReturn(order(ADMIN_ID, 999L));

        mvc.perform(get("/api/orders/5").principal(superAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amount").value(10000))
            .andExpect(jsonPath("$.totalAmount").value(10000))
            .andExpect(jsonPath("$.vendorFee").value(3000));
    }

    @Test
    void 발주사_상세는_view_VENDOR가_와도_수수료를_포함한_금액() throws Exception {
        when(getOrder.getOrder(anyLong(), anyBoolean())).thenReturn(order(555L, COMPANY_ID));

        mvc.perform(get("/api/orders/5").param("view", "VENDOR").principal(partner(CompanyType.ORDERING)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amount").value(10000));
    }

    @Test
    void 슈퍼관리자_view_VENDOR_이력은_금액_라인을_숨기고_전화번호는_유지한다() throws Exception {
        when(getHistory.getHistory(5L)).thenReturn(List.of(new OrderHistoryResult(1L, 5L, OrderHistoryAction.UPDATED,
            "상품금액: 10000\n주문자: 010-1111-2222", "회사", "관리자", 1L, "2026-11-29 10:00")));

        mvc.perform(get("/api/orders/5/history").param("view", "VENDOR").principal(superAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].detail").value("주문자: 010-1111-2222"));
    }

    @Test
    void 슈퍼관리자_view_없는_이력은_금액_라인을_그대로_보여준다() throws Exception {
        when(getHistory.getHistory(5L)).thenReturn(List.of(new OrderHistoryResult(1L, 5L, OrderHistoryAction.UPDATED,
            "상품금액: 10000", "회사", "관리자", 1L, "2026-11-29 10:00")));

        mvc.perform(get("/api/orders/5/history").principal(superAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].detail").value("상품금액: 10000"));
    }

    @Test
    void 슈퍼관리자_view_VENDOR_금액수정내역은_수수료를_제외한_금액() throws Exception {
        when(getOrder.getOrder(anyLong(), anyBoolean())).thenReturn(order(ADMIN_ID, 999L));
        when(getAdjustments.getAdjustments(5L)).thenReturn(List.of(new PriceAdjustmentResult(1L, 5L, "요청자", false,
            "2026-11-29 10:00", 10000L, -1000L, 9000L, "사유", "PENDING", null, false, null, null)));

        mvc.perform(get("/api/orders/5/price-adjustments").param("view", "VENDOR").principal(superAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].beforeTotal").value(7000))
            .andExpect(jsonPath("$[0].afterTotal").value(6000))
            .andExpect(jsonPath("$[0].adjustAmount").value(-1000));
    }

    @Test
    void 슈퍼관리자_view_없는_금액수정내역은_수수료를_포함한_금액() throws Exception {
        when(getOrder.getOrder(anyLong(), anyBoolean())).thenReturn(order(ADMIN_ID, 999L));
        when(getAdjustments.getAdjustments(5L)).thenReturn(List.of(new PriceAdjustmentResult(1L, 5L, "요청자", false,
            "2026-11-29 10:00", 10000L, -1000L, 9000L, "사유", "PENDING", null, false, null, null)));

        mvc.perform(get("/api/orders/5/price-adjustments").principal(superAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].beforeTotal").value(10000))
            .andExpect(jsonPath("$[0].afterTotal").value(9000));
    }

    private static final String PREVIEW_BODY = "{\"orderId\":5,\"vendorId\":1,\"productId\":2,\"quantity\":2,\"extraCost\":1000}";

    @Test
    void 금액_미리보기는_수주사_전용_계정이면_금지된다() throws Exception {
        mvc.perform(post("/api/orders/amount-preview").contentType(MediaType.APPLICATION_JSON).content(PREVIEW_BODY)
                .principal(partner(CompanyType.VENDOR)))
            .andExpect(status().isForbidden());
        verify(previewAmount, never()).preview(any());
    }

    @Test
    void 금액_미리보기는_다른_회사_주문이면_발주사도_금지된다() throws Exception {
        when(getOrder.getOrder(5L)).thenReturn(order(ADMIN_ID, 999L));

        mvc.perform(post("/api/orders/amount-preview").contentType(MediaType.APPLICATION_JSON).content(PREVIEW_BODY)
                .principal(partner(CompanyType.ORDERING)))
            .andExpect(status().isForbidden());
        verify(previewAmount, never()).preview(any());
    }

    @Test
    void 금액_미리보기는_발주사_본인_주문이면_허용되고_수수료를_응답하지_않는다() throws Exception {
        when(getOrder.getOrder(5L)).thenReturn(order(ADMIN_ID, COMPANY_ID));
        when(previewAmount.preview(any())).thenReturn(new OrderAmountPreview(53000L, 106000L, 0L, 107000L));

        mvc.perform(post("/api/orders/amount-preview").contentType(MediaType.APPLICATION_JSON).content(PREVIEW_BODY)
                .principal(partner(CompanyType.ORDERING)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.unitPrice").value(53000))
            .andExpect(jsonPath("$.amount").value(106000))
            .andExpect(jsonPath("$.totalAmount").value(107000))
            .andExpect(jsonPath("$.vendorFee").doesNotExist());
    }

    @Test
    void 금액_미리보기는_슈퍼관리자면_회사_검증_없이_허용된다() throws Exception {
        when(previewAmount.preview(any())).thenReturn(new OrderAmountPreview(53000L, 106000L, 0L, 107000L));

        mvc.perform(post("/api/orders/amount-preview").contentType(MediaType.APPLICATION_JSON).content(PREVIEW_BODY)
                .principal(superAdmin()))
            .andExpect(status().isOk());
    }

    private static OrderResult order(Long vendorId, Long orderingCompanyId) {
        return new OrderResult(
            5L, "ORD-5", vendorId, null, "수주사", null,
            orderingCompanyId, "발주사", null,
            "수주완료", null, "상품", 1, 10000L,
            null, 10000L, 3000L, null,
            "2026-12-01", "ANY", null, null, null, null, null,
            null, null, null, null, null, null, null,
            "홍길동", "010-1111-2222", null, null,
            false, false, null, null, null,
            null, null, null, null, null, null, 0,
            false, null, null, false, null, null, null,
            false, null, 0L, null);
    }
}
