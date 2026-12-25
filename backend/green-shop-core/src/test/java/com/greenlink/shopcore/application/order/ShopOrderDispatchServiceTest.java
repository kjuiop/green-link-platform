package com.greenlink.shopcore.application.order;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.dto.OnurimOrderRequest;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.OnurimOrderException;
import com.greenlink.shopcore.application.order.service.ShopOrderDispatchService;
import com.greenlink.shopcore.application.order.service.ShopOrderDispatchWriter;
import com.greenlink.shopcore.application.order.usecase.ShopOrderDispatchUseCase.DispatchCommand;
import com.greenlink.shopcore.application.order.usecase.ShopOrderDispatchUseCase.DispatchOptions;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.domain.vendorregion.model.VendorRegion;
import com.greenlink.shopcore.domain.vendorregion.port.VendorRegionRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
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
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 직원 발주 확정(#1107) — 허용·거부·정상 회귀 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShopOrderDispatchServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 11, 9, 0);
    private static final ManagementActor PARTNER = new ManagementActor(10L, 7L, ShopRole.PARTNER_ADMIN);
    private static final String ORDER_NO = "S-20261211-AAA111";

    @Mock ShopOrderRepository orderRepository;
    @Mock BrandSaleSettingRepository saleSettingRepository;
    @Mock VendorRegionRepository regionRepository;
    @Mock OnurimOrderGateway gateway;
    @Mock BrandAccessUseCase brandAccess;
    @Mock AuditRecorder audit;
    ShopOrderDispatchService service;
    ShopOrder order;

    // 수주사 3(서울 종로구), 4(서울 전체), 5(경기). 상품 41·42 = 수주사 3, 43 = 수주사 4, 44 = 수주사 5, 45 = 수주사 3 판매 불가
    private static final BrandSaleSetting P41 = setting(41L, 101L, 3L, "종로꽃집", "근조 3단", 53000, true);
    private static final BrandSaleSetting P42 = setting(42L, 102L, 3L, "종로꽃집", "꽃바구니", 30000, true);
    private static final BrandSaleSetting P43 = setting(43L, 103L, 4L, "서울꽃집", "근조 3단", 56000, true);
    private static final BrandSaleSetting P44 = setting(44L, 104L, 5L, "경기꽃집", "근조 3단", 50000, true);
    private static final BrandSaleSetting P45 = setting(45L, 105L, 3L, "종로꽃집", "단종 상품", 10000, false);

    private static BrandSaleSetting setting(Long id, Long productId, Long vendorId, String vendorName, String name,
                                            long onurimPrice, boolean sellable) {
        return BrandSaleSetting.of(id, 1L, productId, vendorId, 70000L, true, vendorName, name, null, 0, null,
            onurimPrice, sellable, false, true, sellable, NOW);
    }

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        service = new ShopOrderDispatchService(orderRepository, saleSettingRepository, regionRepository, gateway,
            brandAccess, new ShopOrderDispatchWriter(orderRepository, audit, org.mockito.Mockito.mock(com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder.class)), clock);
        order = staffOrder(details("서울", "종로구"), ShopCustomerOrderStatus.RECEIVED);
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willAnswer(inv -> Optional.of(order));
        given(orderRepository.save(any())).willAnswer(inv -> inv.getArgument(0));
        given(saleSettingRepository.findAllByBrandId(1L)).willReturn(List.of(P41, P42, P43, P44, P45));
        given(saleSettingRepository.findAllByIdInAndBrandId(anyCollection(), eq(1L))).willAnswer(inv -> {
            Collection<Long> ids = inv.getArgument(0);
            return List.of(P41, P42, P43, P44, P45).stream().filter(s -> ids.contains(s.getId())).toList();
        });
        given(regionRepository.findByVendorCompanyIdIn(anyCollection())).willAnswer(inv -> {
            Collection<Long> ids = inv.getArgument(0);
            return List.of(new VendorRegion(3L, "서울", "종로구"), new VendorRegion(4L, "서울", "전체"),
                new VendorRegion(5L, "경기", "전체")).stream().filter(r -> ids.contains(r.vendorCompanyId())).toList();
        });
        given(gateway.place(any())).willReturn(new OnurimOrderGateway.Placed(500L, "DF-500"));
    }

    private static ShopOrderDetails details(String sido, String sigungu) {
        return new ShopOrderDetails("홍길동", "01012345678", "김상주", null, "서울 종로구 대학로 101", null,
            NOW.plusDays(1), null, "삼가 고인의 명복을 빕니다", "서울대병원 장례식장", sido, sigungu, "FUNERAL",
            "고객 요청: 오전 배송");
    }

    /** 줄 31 = 판매 설정 41(종로꽃집), 줄 32 = 자체 상품, 판매가 합계 160,000 */
    private static ShopOrder staffOrder(ShopOrderDetails d, ShopCustomerOrderStatus orderStatus) {
        List<ShopOrderItem> items = List.of(
            ShopOrderItem.restore(31L, 41L, 101L, 3L, "종로꽃집", "근조 3단", null, 1, 90000L, 53000L, 90000L, null),
            ShopOrderItem.restore(32L, null, null, null, null, "우리집 바구니", "중", 1, 70000L, null, 70000L, 12L));
        return ShopOrder.restore(5L, 3L, ORDER_NO, 1L, 7L, ShopOrderStatus.NOT_DISPATCHED, d, 160000L, null,
                NOW.minusHours(1), items)
            .withIntake(new ShopOrderIntake(OrderChannel.PHONE, 10L, "직원", null, "故 김철수님 영전에",
                "빈소 3호실로", "단골, 외상 가능", null, 0, null, null), orderStatus, NOW.minusHours(1), "직원");
    }

    private static DispatchCommand command(Long version, Long vendorId, Long forLine31, Long forLine32) {
        return new DispatchCommand(version, vendorId,
            List.of(new DispatchCommand.Line(31L, forLine31), new DispatchCommand.Line(32L, forLine32)));
    }

    private void assertCode(Runnable call, ShopErrorCode code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    void 발주_창은_배송_지역_수주사와_판매_가능한_상품만_보여준다() {
        DispatchOptions options = service.options(PARTNER, 1L, 5L);

        verify(brandAccess).requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 1L);
        assertThat(options.missing()).isEmpty();
        assertThat(options.vendors()).extracting(DispatchOptions.Vendor::name).containsExactly("서울꽃집", "종로꽃집");
        DispatchOptions.Vendor jongno = options.vendors().get(1);
        assertThat(jongno.products()).extracting(DispatchOptions.Product::settingId).containsExactly(41L, 42L);
        assertThat(jongno.products().getFirst().onurimPrice()).isEqualTo(53000L);
    }

    @Test
    void 지역이_없으면_수주사_없이_빠진_항목을_알려준다() {
        order = staffOrder(details(null, null), ShopCustomerOrderStatus.RECEIVED);
        DispatchOptions options = service.options(PARTNER, 1L, 5L);
        assertThat(options.vendors()).isEmpty();
        assertThat(options.missing()).containsExactly("시도", "시군구");
    }

    @Test
    void 발주_확정하면_온우림에_발주가와_전달_메모만_보내고_발주완료로_기록한다() {
        ShopOrder result = service.dispatch(PARTNER, 1L, 5L, command(3L, 3L, 41L, 42L));

        ArgumentCaptor<OnurimOrderRequest> sent = ArgumentCaptor.forClass(OnurimOrderRequest.class);
        verify(gateway).place(sent.capture());
        OnurimOrderRequest r = sent.getValue();
        assertThat(r.externalRef()).isEqualTo(ORDER_NO);
        assertThat(r.orderingCompanyId()).isEqualTo(7L);
        assertThat(r.vendorCompanyId()).isEqualTo(3L);
        assertThat(r.items()).containsExactly(new OnurimOrderRequest.Item(101L, 1), new OnurimOrderRequest.Item(102L, 1));
        // 판매가(160,000)가 아니라 발주가 합계
        assertThat(r.expectedTotalAmount()).isEqualTo(83000L);
        assertThat(r.sido()).isEqualTo("서울특별시");
        assertThat(r.sigungu()).isEqualTo("종로구");
        assertThat(r.eventType()).isEqualTo("장례식");
        // 수주사 전달 메모 + 카드만. 내부 메모·고객 요청 메모는 보내지 않는다
        assertThat(r.vendorMemo()).isEqualTo("빈소 3호실로\n[카드] 故 김철수님 영전에");
        assertThat(r.vendorMemo()).doesNotContain("단골").doesNotContain("오전 배송");

        assertThat(result.getStatus()).isEqualTo(ShopOrderStatus.ORDERED);
        assertThat(result.getHandOff().onurimOrderNumber()).isEqualTo("DF-500");
        assertThat(result.getItems()).extracting(ShopOrderItem::getOnurimProductId).containsExactly(101L, 102L);
        assertThat(result.getItems()).extracting(ShopOrderItem::getUnitPrice).containsExactly(90000L, 70000L);
        assertThat(result.getItems().get(1).getOwnProductId()).isEqualTo(12L);
        verify(orderRepository).save(order);
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().action()).isEqualTo(AuditAction.ORDER_DISPATCH);
        assertThat(entry.getValue().summary()).contains(ORDER_NO, "종로꽃집", "83,000원", "DF-500");
    }

    @Test
    void 판매_설정_줄도_다른_수주사_상품으로_보낼_수_있다() {
        service.dispatch(PARTNER, 1L, 5L, command(3L, 4L, 43L, 43L));
        ArgumentCaptor<OnurimOrderRequest> sent = ArgumentCaptor.forClass(OnurimOrderRequest.class);
        verify(gateway).place(sent.capture());
        assertThat(sent.getValue().vendorCompanyId()).isEqualTo(4L);
        assertThat(sent.getValue().expectedTotalAmount()).isEqualTo(112000L);
        assertThat(order.getItems().getFirst().getSaleSettingId()).isEqualTo(41L);
        assertThat(order.getItems().getFirst().getVendorName()).isEqualTo("서울꽃집");
    }

    @Test
    void 미발주_접수_주문이_아니면_거부한다() {
        order = staffOrder(details("서울", "종로구"), ShopCustomerOrderStatus.ON_HOLD);
        assertCode(() -> service.dispatch(PARTNER, 1L, 5L, command(3L, 3L, 41L, 42L)), ShopErrorCode.ORDER_DISPATCH_NOT_ALLOWED);
        assertCode(() -> service.options(PARTNER, 1L, 5L), ShopErrorCode.ORDER_DISPATCH_NOT_ALLOWED);
        verify(gateway, never()).place(any());
    }

    @Test
    void 버전이_다르면_다른_관리자가_먼저_수정한_것으로_거부한다() {
        assertCode(() -> service.dispatch(PARTNER, 1L, 5L, command(2L, 3L, 41L, 42L)), ShopErrorCode.ORDER_REVISE_CONFLICT);
        verify(gateway, never()).place(any());
    }

    @Test
    void 필수값이_빠지면_항목_이름과_함께_거부한다() {
        order = staffOrder(details("서울", null), ShopCustomerOrderStatus.RECEIVED);
        assertThatThrownBy(() -> service.dispatch(PARTNER, 1L, 5L, command(3L, 3L, 41L, 42L)))
            .isInstanceOfSatisfying(ShopBusinessException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_DISPATCH_MISSING);
                assertThat(e.getMessage()).contains("시군구");
            });
        verify(gateway, never()).place(any());
    }

    @Test
    void 잘못된_매핑은_온우림에_보내지_않고_거부한다() {
        // 줄 하나 빠짐
        assertCode(() -> service.dispatch(PARTNER, 1L, 5L, new DispatchCommand(3L, 3L,
            List.of(new DispatchCommand.Line(31L, 41L)))), ShopErrorCode.ORDER_DISPATCH_INVALID);
        // 다른 수주사 상품 섞임
        assertCode(() -> service.dispatch(PARTNER, 1L, 5L, command(3L, 3L, 41L, 43L)), ShopErrorCode.ORDER_DISPATCH_INVALID);
        // 판매 불가 상품
        assertCode(() -> service.dispatch(PARTNER, 1L, 5L, command(3L, 3L, 41L, 45L)), ShopErrorCode.ORDER_DISPATCH_INVALID);
        // 다른 브랜드·없는 상품
        assertCode(() -> service.dispatch(PARTNER, 1L, 5L, command(3L, 3L, 41L, 999L)), ShopErrorCode.ORDER_DISPATCH_INVALID);
        // 배송 지역 밖 수주사(경기)
        assertCode(() -> service.dispatch(PARTNER, 1L, 5L, command(3L, 5L, 44L, 44L)), ShopErrorCode.ORDER_DISPATCH_INVALID);
        // 주문에 없는 줄
        assertCode(() -> service.dispatch(PARTNER, 1L, 5L, new DispatchCommand(3L, 3L,
            List.of(new DispatchCommand.Line(31L, 41L), new DispatchCommand.Line(99L, 42L)))), ShopErrorCode.ORDER_DISPATCH_INVALID);
        verify(gateway, never()).place(any());
        assertThat(order.getStatus()).isEqualTo(ShopOrderStatus.NOT_DISPATCHED);
    }

    @Test
    void 온우림_실패는_안내로_바꾸고_주문은_미발주_그대로() {
        willThrow(new OnurimOrderException(false, "POINT_001", "포인트 부족")).given(gateway).place(any());
        assertCode(() -> service.dispatch(PARTNER, 1L, 5L, command(3L, 3L, 41L, 42L)), ShopErrorCode.ORDER_DISPATCH_POINT);

        willThrow(new OnurimOrderException(false, "SHOPSVC_003", "금액")).given(gateway).place(any());
        assertCode(() -> service.dispatch(PARTNER, 1L, 5L, command(3L, 3L, 41L, 42L)), ShopErrorCode.ORDER_DISPATCH_PRICE_CHANGED);

        willThrow(new OnurimOrderException(false, "SHOPSVC_002", "꽃집")).given(gateway).place(any());
        assertCode(() -> service.dispatch(PARTNER, 1L, 5L, command(3L, 3L, 41L, 42L)), ShopErrorCode.ORDER_DISPATCH_VENDOR);

        willThrow(new OnurimOrderException(false, "SHOPSVC_001", "기능")).given(gateway).place(any());
        assertCode(() -> service.dispatch(PARTNER, 1L, 5L, command(3L, 3L, 41L, 42L)), ShopErrorCode.ORDER_DISPATCH_FEATURE_OFF);

        willThrow(new OnurimOrderException(true, null, "연결 실패")).given(gateway).place(any());
        assertCode(() -> service.dispatch(PARTNER, 1L, 5L, command(3L, 3L, 41L, 42L)), ShopErrorCode.ORDER_DISPATCH_FAILED);

        verify(orderRepository, never()).save(any());
        verify(audit, never()).record(any());
        assertThat(order.getStatus()).isEqualTo(ShopOrderStatus.NOT_DISPATCHED);
    }

    @Test
    void 발주_중_다른_관리자가_수정했으면_기록하되_감사_로그에_남긴다() {
        ShopOrder revised = staffOrder(details("서울", "종로구"), ShopCustomerOrderStatus.RECEIVED);
        ShopOrder revisedV4 = ShopOrder.restore(5L, 4L, ORDER_NO, 1L, 7L, ShopOrderStatus.NOT_DISPATCHED,
            revised.getDetails(), revised.getTotalAmount(), null, revised.getCreatedAt(), revised.getItems())
            .withIntake(revised.getIntake(), ShopCustomerOrderStatus.RECEIVED, NOW, "직원");
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(order), Optional.of(revisedV4));

        ShopOrder result = service.dispatch(PARTNER, 1L, 5L, command(3L, 3L, 41L, 42L));

        assertThat(result.getStatus()).isEqualTo(ShopOrderStatus.ORDERED);
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().summary()).contains("발주 중 수정됨");
    }

    @Test
    void 그사이_다른_요청이_먼저_기록했으면_그_결과를_돌려준다() {
        ShopOrder already = staffOrder(details("서울", "종로구"), ShopCustomerOrderStatus.RECEIVED);
        already.markDispatched(already.getItems().stream().map(i -> i.dispatchAs(P41)).toList(), "S-20261211-AAA111", 500L, "DF-500",
            "종로꽃집", NOW);
        ShopOrder fresh = order;
        // 확인할 때는 미발주, 기록하려고 다시 읽으면 이미 발주완료
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(fresh), Optional.of(already),
            Optional.of(already));

        ShopOrder result = service.dispatch(PARTNER, 1L, 5L, command(3L, 3L, 41L, 42L));

        assertThat(result.getStatus()).isEqualTo(ShopOrderStatus.ORDERED);
        verify(orderRepository, never()).save(any());
        verify(audit, never()).record(any());
    }

    // ---- #1109 ----

    /** 같은 주문을 복사해 발주된 다른 주문(id 6). 진행 상태 progress */
    private ShopOrder liveCopy(String progress) {
        ShopOrder copy = ShopOrder.restore(6L, 1L, "S-20261211-BBB222", 1L, 7L, ShopOrderStatus.NOT_DISPATCHED,
                details("서울", "종로구"), 160000L, null, NOW.minusHours(2), order.getItems())
            .withIntake(order.getIntake(), ShopCustomerOrderStatus.RECEIVED, NOW, "직원");
        copy.markDispatched(copy.getItems().stream().map(i -> i.dispatchAs(P41)).toList(), "S-20261211-BBB222", 700L,
            "DF-700", "종로꽃집", NOW);
        if (progress != null) {
            copy.applyProgress(new com.greenlink.shopcore.domain.order.model.OnurimProgress(progress, null, null, NOW,
                "종로꽃집"));
        }
        return copy;
    }

    @Test
    void 온우림에서_취소된_주문은_새_참조번호로_다시_발주하고_이전_발주를_남긴다() {
        order.markDispatched(order.getItems().stream().map(i -> i.dispatchAs(P41)).toList(), ORDER_NO, 400L, "DF-400",
            "종로꽃집", NOW.minusHours(1));
        order.applyProgress(new com.greenlink.shopcore.domain.order.model.OnurimProgress("CANCELLED", null, null, NOW,
            "종로꽃집"));
        // DB 에서 다시 읽은 것처럼 줄 id 를 붙인다
        List<ShopOrderItem> saved = List.of(
            ShopOrderItem.restore(31L, 41L, 101L, 3L, "종로꽃집", "근조 3단", null, 1, 90000L, 53000L, 90000L, null),
            ShopOrderItem.restore(32L, null, 101L, 3L, "종로꽃집", "우리집 바구니", "중", 1, 70000L, 53000L, 70000L, 12L));
        order = ShopOrder.restore(5L, 3L, ORDER_NO, 1L, 7L, order.getStatus(), order.getDetails(), order.getTotalAmount(),
                null, order.getCreatedAt(), saved)
            .withIntake(order.getIntake(), ShopCustomerOrderStatus.RECEIVED, NOW, "직원")
            .withHandOff(order.getHandOff()).withProgress(order.getProgress());

        assertThat(service.options(PARTNER, 1L, 5L).redispatch()).isTrue();
        ShopOrder result = service.dispatch(PARTNER, 1L, 5L, command(3L, 4L, 43L, 43L));

        ArgumentCaptor<OnurimOrderRequest> sent = ArgumentCaptor.forClass(OnurimOrderRequest.class);
        verify(gateway).place(sent.capture());
        assertThat(sent.getValue().externalRef()).isEqualTo(ORDER_NO + "-2");
        assertThat(result.getOnurimRef()).isEqualTo(ORDER_NO + "-2");
        assertThat(result.getHandOff().onurimOrderNumber()).isEqualTo("DF-500");
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().summary()).contains("이전 발주 DF-400(온우림 취소) 다시 발주");
    }

    @Test
    void 비슷한_발주는_배송시간_형식과_직접입력_문구를_함께_준다() {
        ShopOrder live = liveCopy("PENDING");
        var i = live.getIntake();
        ShopOrder custom = live.withIntake(new com.greenlink.shopcore.domain.order.model.ShopOrderIntake(i.channel(),
                i.receivedByAdminId(), i.receivedByName(), i.eventAt(), i.cardMessage(), i.vendorMemo(), i.internalMemo(),
                i.paymentTerms(), i.adjustmentAmount(), i.adjustmentReason(), i.idempotencyKey(),
                com.greenlink.shopcore.domain.order.model.DeliveryTimeType.CUSTOM, "오후 3시 전 도착", null, null),
            ShopCustomerOrderStatus.RECEIVED, NOW, "직원");
        given(orderRepository.findSameDayForDuplicate(eq(1L), any(), any(), any(Integer.class)))
            .willReturn(List.of(order, custom));

        assertThat(service.options(PARTNER, 1L, 5L).liveSimilar()).singleElement().satisfies(l -> {
            assertThat(l.deliveryTimeType()).isEqualTo("CUSTOM");
            assertThat(l.deliveryTimeCustom()).isEqualTo("오후 3시 전 도착");
        });
    }

    @Test
    void 진행_중인_비슷한_발주가_있으면_확인해야_발주한다() {
        given(orderRepository.findSameDayForDuplicate(eq(1L), any(), any(), any(Integer.class)))
            .willReturn(List.of(order, liveCopy("ACCEPTED")));

        DispatchOptions options = service.options(PARTNER, 1L, 5L);
        assertThat(options.liveSimilar()).singleElement().satisfies(l -> {
            assertThat(l.orderNo()).isEqualTo("S-20261211-BBB222");
            assertThat(l.onurimOrderNumber()).isEqualTo("DF-700");
            assertThat(l.vendorName()).isEqualTo("종로꽃집");
            assertThat(l.progressStatus()).isEqualTo("ACCEPTED");
            assertThat(l.matched()).contains("RECIPIENT");
            assertThat(l.deliveryTimeType()).isEqualTo("BY");
            assertThat(l.deliveryTimeCustom()).isNull();
        });

        assertCode(() -> service.dispatch(PARTNER, 1L, 5L, command(3L, 3L, 41L, 42L)),
            ShopErrorCode.ORDER_DISPATCH_SIMILAR_LIVE);
        verify(gateway, never()).place(any());

        service.dispatch(PARTNER, 1L, 5L, new DispatchCommand(3L, 3L,
            List.of(new DispatchCommand.Line(31L, 41L), new DispatchCommand.Line(32L, 42L)), true));
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().summary()).contains("진행 중 비슷한 주문 확인: S-20261211-BBB222");
    }

    @Test
    void 취소되거나_배송_끝난_비슷한_발주와_미발주_주문은_경고하지_않는다() {
        ShopOrder notDispatched = ShopOrder.restore(7L, 0L, "S-20261211-CCC333", 1L, 7L, ShopOrderStatus.NOT_DISPATCHED,
                details("서울", "종로구"), 160000L, null, NOW, order.getItems())
            .withIntake(order.getIntake(), ShopCustomerOrderStatus.RECEIVED, NOW, "직원");
        given(orderRepository.findSameDayForDuplicate(eq(1L), any(), any(), any(Integer.class)))
            .willReturn(List.of(order, liveCopy("CANCELLED"), liveCopy("DELIVERED"), notDispatched));

        assertThat(service.options(PARTNER, 1L, 5L).liveSimilar()).isEmpty();
        service.dispatch(PARTNER, 1L, 5L, command(3L, 3L, 41L, 42L));
        verify(gateway).place(any());
    }
}
