package com.greenlink.admin.adapter.in.web;

import com.greenlink.admin.global.exception.GlobalExceptionHandler;
import com.greenlink.admin.security.InternalSecretVerifier;
import com.greenlink.core.application.shopservice.dto.PlaceShopOrderCommand;
import com.greenlink.core.application.shopservice.dto.ShopCatalogProductPage;
import com.greenlink.core.application.shopservice.dto.ShopCatalogVendorResult;
import com.greenlink.core.application.shopservice.dto.ShopOrderResult;
import com.greenlink.core.application.shopservice.dto.ShopProductResult;
import com.greenlink.core.application.shopservice.usecase.GetShopCatalogSnapshotUseCase;
import com.greenlink.core.application.shopservice.usecase.GetShopCatalogUseCase;
import com.greenlink.core.application.shopservice.usecase.GetShopOrderStatusUseCase;
import com.greenlink.core.application.shopservice.usecase.PlaceShopOrderUseCase;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.point.PointErrorCode;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InternalShopServiceControllerTest {

    private static final String BODY = """
            {"externalRef":"shop-1","orderingCompanyId":7,"vendorCompanyId":1,
             "items":[{"productId":10,"quantity":2}],"expectedTotalAmount":106000,
             "sido":"서울특별시","sigungu":"강남구","deliveryDate":"2026-12-24","deliveryTimeType":"3시간이내","address":"서울 강남구 1",
             "ordererName":"주문자","ordererPhone":"010-1111-1111",
             "recipientName":"받는분","recipientPhone":"010-2222-2222","sendPhotoToOrderer":true}
            """;

    private final GetShopCatalogUseCase catalog = mock(GetShopCatalogUseCase.class);
    private final GetShopCatalogSnapshotUseCase snapshot = mock(GetShopCatalogSnapshotUseCase.class);
    private final PlaceShopOrderUseCase placeOrder = mock(PlaceShopOrderUseCase.class);
    private final GetShopOrderStatusUseCase status = mock(GetShopOrderStatusUseCase.class);
    private final com.greenlink.core.application.shopservice.usecase.SendShopVerificationSmsUseCase verificationSms =
            mock(com.greenlink.core.application.shopservice.usecase.SendShopVerificationSmsUseCase.class);

    private final com.greenlink.core.application.shopservice.usecase.ReassignShopOrderUseCase reassign =
            mock(com.greenlink.core.application.shopservice.usecase.ReassignShopOrderUseCase.class);

    private final com.greenlink.core.application.shopservice.usecase.GetShopOrderPhotosUseCase photos =
            mock(com.greenlink.core.application.shopservice.usecase.GetShopOrderPhotosUseCase.class);

    private final com.greenlink.core.application.shopservice.usecase.UpdateShopOrderDeliveryUseCase delivery =
            mock(com.greenlink.core.application.shopservice.usecase.UpdateShopOrderDeliveryUseCase.class);

    private MockMvc mvc(String secret) {
        return MockMvcBuilders.standaloneSetup(
                        new InternalShopServiceController(new InternalSecretVerifier(secret), catalog, snapshot, placeOrder, status,
                                verificationSms, reassign, photos, delivery))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void 시크릿_헤더가_없으면_403이고_유스케이스를_호출하지_않는다() throws Exception {
        mvc("s3cret").perform(get("/internal/shop/vendors")).andExpect(status().isForbidden());
        mvc("s3cret").perform(post("/internal/shop/orders").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());

        verify(placeOrder, never()).place(any());
    }

    @Test
    void 배송사진은_시크릿이_맞아야_돌려준다() throws Exception {
        given(photos.getPhotos("shop-1")).willReturn(List.of(new com.greenlink.core.application.shopservice.dto.ShopOrderPhotoResult(
                3L, "https://b.s3.ap-northeast-2.amazonaws.com/orders/5/a.jpg", "SITE", true, "2026-12-11 10:00")));

        mvc("s3cret").perform(get("/internal/shop/orders/shop-1/photos").header("X-Internal-Secret", "bad"))
                .andExpect(status().isForbidden());
        verify(photos, never()).getPhotos(any());

        mvc("s3cret").perform(get("/internal/shop/orders/shop-1/photos").header("X-Internal-Secret", "s3cret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].photoUrl").value("https://b.s3.ap-northeast-2.amazonaws.com/orders/5/a.jpg"))
                .andExpect(jsonPath("$[0].photoType").value("SITE"))
                .andExpect(jsonPath("$[0].sendToCustomer").value(true));
    }

    @Test
    void 시크릿이_틀리면_403이다() throws Exception {
        mvc("s3cret").perform(get("/internal/shop/orders/shop-1").header("X-Internal-Secret", "bad"))
                .andExpect(status().isForbidden());
    }

    @Test
    void 카탈로그_스냅샷은_시크릿이_없으면_403이고_유스케이스를_호출하지_않는다() throws Exception {
        mvc("s3cret").perform(get("/internal/shop/catalog/products")).andExpect(status().isForbidden());
        mvc("s3cret").perform(get("/internal/shop/catalog/vendors").header("X-Internal-Secret", "bad"))
                .andExpect(status().isForbidden());

        verify(snapshot, never()).getProducts(org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyInt());
        verify(snapshot, never()).getVendors();
    }

    @Test
    void 카탈로그_상품_스냅샷은_파라미터를_전달하고_수수료_필드를_노출하지_않는다() throws Exception {
        given(snapshot.getProducts(5L, 2)).willReturn(new ShopCatalogProductPage(
                List.of(new ShopCatalogProductPage.Item(10L, 1L, "근조화환", 53000, true, false, true, "MEMORIAL", 1, "메모")), 10L));

        mvc("s3cret").perform(get("/internal/shop/catalog/products?afterId=5&size=2").header("X-Internal-Secret", "s3cret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].productId").value(10))
                .andExpect(jsonPath("$.items[0].price").value(53000))
                .andExpect(jsonPath("$.items[0].deleted").value(false))
                .andExpect(jsonPath("$.items[0].vendorFee").doesNotExist())
                .andExpect(jsonPath("$.items[0].fee").doesNotExist())
                .andExpect(jsonPath("$.nextAfterId").value(10));
    }

    @Test
    void 카탈로그_상품_스냅샷의_기본_파라미터는_afterId_0_size_200이다() throws Exception {
        given(snapshot.getProducts(0L, 200)).willReturn(new ShopCatalogProductPage(List.of(), null));

        mvc("s3cret").perform(get("/internal/shop/catalog/products").header("X-Internal-Secret", "s3cret"))
                .andExpect(status().isOk());

        verify(snapshot).getProducts(0L, 200);
    }

    @Test
    void 카탈로그_수주사_스냅샷을_돌려준다() throws Exception {
        given(snapshot.getVendors()).willReturn(List.of(new ShopCatalogVendorResult(1L, "가게A", false,
                List.of(new ShopCatalogVendorResult.Region("서울특별시", "전체")))));

        mvc("s3cret").perform(get("/internal/shop/catalog/vendors").header("X-Internal-Secret", "s3cret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].companyId").value(1))
                .andExpect(jsonPath("$[0].available").value(false))
                .andExpect(jsonPath("$[0].regions[0].sido").value("서울특별시"));
    }

    @Test
    void 상품_목록을_돌려준다() throws Exception {
        given(catalog.getProducts(1L)).willReturn(List.of(new ShopProductResult(10L, "근조화환", 53000, "MEMORIAL", 1, "메모")));

        mvc("s3cret").perform(get("/internal/shop/vendors/1/products").header("X-Internal-Secret", "s3cret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].price").value(53000))
                .andExpect(jsonPath("$[0].category").value("MEMORIAL"));
    }

    @Test
    void 발주_요청이_명령으로_변환되고_결과를_돌려준다() throws Exception {
        given(placeOrder.place(any())).willReturn(new ShopOrderResult(500L, "DF-1", "PENDING", 106000, false));

        mvc("s3cret").perform(post("/internal/shop/orders").header("X-Internal-Secret", "s3cret")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(500))
                .andExpect(jsonPath("$.alreadyExisted").value(false));

        ArgumentCaptor<PlaceShopOrderCommand> cmd = ArgumentCaptor.forClass(PlaceShopOrderCommand.class);
        verify(placeOrder).place(cmd.capture());
        assertThat(cmd.getValue().externalRef()).isEqualTo("shop-1");
        assertThat(cmd.getValue().orderingCompanyId()).isEqualTo(7L);
        assertThat(cmd.getValue().items()).hasSize(1);
        assertThat(cmd.getValue().expectedTotalAmount()).isEqualTo(106000L);
        assertThat(cmd.getValue().sendPhotoToOrderer()).isTrue();
    }

    @Test
    void 필수값이_빠진_발주_요청은_400이다() throws Exception {
        mvc("s3cret").perform(post("/internal/shop/orders").header("X-Internal-Secret", "s3cret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"externalRef\":\"shop-1\",\"items\":[]}"))
                .andExpect(status().isBadRequest());

        verify(placeOrder, never()).place(any());
    }

    private void assertBadRequest(String body) throws Exception {
        mvc("s3cret").perform(post("/internal/shop/orders").header("X-Internal-Secret", "s3cret")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        verify(placeOrder, never()).place(any());
    }

    @Test
    void deliveryTimeType이_없으면_400이다() throws Exception {
        assertBadRequest(BODY.replace("\"deliveryTimeType\":\"3시간이내\",", ""));
    }

    @Test
    void 컬럼_길이를_넘는_주소는_400이다() throws Exception {
        assertBadRequest(BODY.replace("서울 강남구 1", "가".repeat(256)));
    }

    @Test
    void 수량이_상한을_넘으면_400이다() throws Exception {
        assertBadRequest(BODY.replace("\"quantity\":2", "\"quantity\":1000"));
    }

    @Test
    void 주문_항목이_상한을_넘으면_400이다() throws Exception {
        String items = String.join(",", java.util.Collections.nCopies(21, "{\"productId\":10,\"quantity\":1}"));
        assertBadRequest(BODY.replace("{\"productId\":10,\"quantity\":2}", items));
    }

    @Test
    void 예치금_부족_오류는_에러_코드와_함께_전달된다() throws Exception {
        given(placeOrder.place(any())).willThrow(new BusinessException(PointErrorCode.INSUFFICIENT_POINT));

        mvc("s3cret").perform(post("/internal/shop/orders").header("X-Internal-Secret", "s3cret")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("POINT_001"));
    }

    @Test
    void 인증_문자는_시크릿이_없으면_403이고_발송하지_않는다() throws Exception {
        mvc("s3cret").perform(post("/internal/shop/verification-sms").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"brandName\":\"AI flower\",\"phone\":\"01012345678\",\"code\":\"123456\"}"))
                .andExpect(status().isForbidden());

        verify(verificationSms, never()).sendShopVerification(any(), any(), any());
    }

    @Test
    void 인증_문자는_시크릿이_맞으면_브랜드_이름과_번호_코드를_넘겨_발송한다() throws Exception {
        mvc("s3cret").perform(post("/internal/shop/verification-sms").header("X-Internal-Secret", "s3cret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"brandName\":\"AI flower\",\"phone\":\"01012345678\",\"code\":\"123456\"}"))
                .andExpect(status().isOk());

        verify(verificationSms).sendShopVerification("AI flower", "01012345678", "123456");
    }

    // ── 거절 주문 재발주(#1072) ──

    @Test
    void 재발주는_비밀값이_없으면_거부하고_유스케이스를_부르지_않는다() throws Exception {
        mvc("s3cret").perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/internal/shop/orders/S-1/reassign")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"vendorCompanyId\":11,\"expectedTotalAmount\":63000}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().is4xxClientError());
        org.mockito.Mockito.verifyNoInteractions(reassign);
    }

    @Test
    void 재발주와_후보_조회는_지역과_금액을_그대로_넘긴다() throws Exception {
        org.mockito.BDDMockito.given(reassign.candidates(org.mockito.ArgumentMatchers.eq("S-1"), any(), any())).willReturn(java.util.List.of(
                new com.greenlink.core.application.shopservice.dto.ShopVendorCandidate(11L, "가게A", 63000, 10000)));
        mvc("s3cret").perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/internal/shop/orders/S-1/vendor-candidates").param("sido", "서울").param("sigungu", "강남구")
                        .header("X-Internal-Secret", "s3cret"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$[0].difference").value(10000));

        mvc("s3cret").perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/internal/shop/orders/S-1/reassign").header("X-Internal-Secret", "s3cret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"vendorCompanyId\":11,\"expectedTotalAmount\":63000,\"sido\":\"서울\",\"sigungu\":\"강남구\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        org.mockito.Mockito.verify(reassign).reassign("S-1", 11L, 63000L, "서울", "강남구");
    }

    @Test
    void 배송지_수정은_시크릿이_있어야_하고_주소가_비면_400() throws Exception {
        String body = "{\"address\":\"서울 강남구 성모병원\",\"addressDetail\":\"3호실\",\"placeName\":\"\",\"actorAdminId\":21}";
        mvc("s3cret").perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/internal/shop/orders/S-1/delivery").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc("s3cret").perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/internal/shop/orders/S-1/delivery").header("X-Internal-Secret", "s3cret")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"address\":\" \"}"))
                .andExpect(status().isBadRequest());
        org.mockito.Mockito.verifyNoInteractions(delivery);

        mvc("s3cret").perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/internal/shop/orders/S-1/delivery").header("X-Internal-Secret", "s3cret")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        org.mockito.Mockito.verify(delivery).updateDelivery("S-1", "서울 강남구 성모병원", "3호실", "", 21L);
    }
}
