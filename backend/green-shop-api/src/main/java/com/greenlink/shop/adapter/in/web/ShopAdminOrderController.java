package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.AdminOrderDetailResponse;
import com.greenlink.shop.adapter.in.web.dto.AdminOrderListResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.order.usecase.ShopOrderHandOffUseCase;
import com.greenlink.shopcore.application.order.usecase.ShopOrderManagementUseCase;
import com.greenlink.shopcore.domain.order.model.ShopOrderProgressFilter;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.greenlink.shop.adapter.in.web.dto.ReceiveOrderRequest;
import com.greenlink.shopcore.application.order.usecase.ShopOrderIntakeUseCase;
import com.greenlink.shopcore.application.order.usecase.ShopOrderCheckUseCase;
import com.greenlink.shopcore.application.order.dto.OrderListQuery;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import com.greenlink.shopcore.application.order.usecase.ShopOrderIntakeLookupUseCase;
import com.greenlink.shopcore.application.order.dto.IntakeCustomerOption;
import com.greenlink.shopcore.application.order.dto.IntakeProductOption;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/brands/{brandId}/orders")
public class ShopAdminOrderController {

    private final ShopOrderManagementUseCase managementUseCase;
    private final ShopOrderHandOffUseCase handOffUseCase;
    private final com.greenlink.shopcore.application.order.usecase.ShopOrderReassignUseCase reassignUseCase;
    private final ShopOrderIntakeUseCase intakeUseCase;
    private final ShopOrderIntakeLookupUseCase intakeLookup;
    private final ShopOrderCheckUseCase checkUseCase;
    private final com.greenlink.shopcore.application.order.usecase.ShopOrderStatusChangeUseCase statusChangeUseCase;
    private final com.greenlink.shopcore.application.order.usecase.ShopOrderReviseUseCase reviseUseCase;
    private final com.greenlink.shopcore.application.order.usecase.ShopOrderDispatchUseCase dispatchUseCase;
    private final com.greenlink.shopcore.application.order.usecase.ShopOrderDeliveryChangeUseCase deliveryChangeUseCase;
    private final com.greenlink.shopcore.application.evidence.usecase.ShopOrderEvidenceUseCase evidenceUseCase;
    private final Clock clock;

    public ShopAdminOrderController(ShopOrderManagementUseCase managementUseCase,
                                    ShopOrderHandOffUseCase handOffUseCase,
                                    com.greenlink.shopcore.application.order.usecase.ShopOrderReassignUseCase reassignUseCase,
                                    ShopOrderIntakeUseCase intakeUseCase,
                                    ShopOrderIntakeLookupUseCase intakeLookup,
                                    ShopOrderCheckUseCase checkUseCase,
                                    com.greenlink.shopcore.application.order.usecase.ShopOrderStatusChangeUseCase statusChangeUseCase,
                                    com.greenlink.shopcore.application.order.usecase.ShopOrderReviseUseCase reviseUseCase,
                                    com.greenlink.shopcore.application.order.usecase.ShopOrderDispatchUseCase dispatchUseCase,
                                    com.greenlink.shopcore.application.order.usecase.ShopOrderDeliveryChangeUseCase deliveryChangeUseCase,
                                    com.greenlink.shopcore.application.evidence.usecase.ShopOrderEvidenceUseCase evidenceUseCase,
                                    Clock clock) {
        this.evidenceUseCase = evidenceUseCase;
        this.deliveryChangeUseCase = deliveryChangeUseCase;
        this.dispatchUseCase = dispatchUseCase;
        this.reviseUseCase = reviseUseCase;
        this.statusChangeUseCase = statusChangeUseCase;
        this.checkUseCase = checkUseCase;
        this.intakeUseCase = intakeUseCase;
        this.intakeLookup = intakeLookup;
        this.reassignUseCase = reassignUseCase;
        this.managementUseCase = managementUseCase;
        this.handOffUseCase = handOffUseCase;
        this.clock = clock;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    @GetMapping
    public AdminOrderListResponse list(@PathVariable Long brandId,
                                       @RequestParam(required = false) ShopOrderStatus status,
                                       @RequestParam(required = false) ShopOrderProgressFilter progress,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) ShopCustomerOrderStatus orderStatus,
                                       @RequestParam(required = false) OrderChannel channel,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deliveryFrom,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deliveryTo,
                                       @RequestParam(defaultValue = "false") boolean uncheckedOnly,
                                       @RequestParam(defaultValue = "false") boolean evidencePendingOnly,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size,
                                       @AuthenticationPrincipal ShopPrincipal principal) {
        OrderListQuery query = new OrderListQuery(status, progress, keyword, orderStatus, channel, deliveryFrom,
            deliveryTo, uncheckedOnly, evidencePendingOnly);
        var result = managementUseCase.list(principal.toActor(), brandId, query, page, size);
        // 증빙 컬럼(#1200): 이 페이지 주문만 한 번에
        var evidence = evidenceUseCase.statuses(brandId,
            result.page().items().stream().map(com.greenlink.shopcore.domain.order.model.ShopOrder::getId).toList());
        return AdminOrderListResponse.from(result, now(), evidence);
    }

    /** 주문 관리 요약 카드(#1089): 오늘 배송·미확인·미발주·온우림 확인 필요 */
    @GetMapping("/summary")
    public com.greenlink.shopcore.domain.order.model.OrderSummary summary(@PathVariable Long brandId,
                                                                         @AuthenticationPrincipal ShopPrincipal principal) {
        return managementUseCase.summary(principal.toActor(), brandId);
    }

    /** 미확인 주문 확인(#1085). 이미 확인된 주문이면 그대로 돌려준다 */
    /** 고객 주문 상태 변경(#1091): 보류·접수로·완료·취소(사유 필수) */
    /** 직원 접수 주문 수정(#1093): 전체 값 + version. 미발주·접수/보류만, 버전이 다르면 409 SHOP_ORDER_027 */
    @org.springframework.web.bind.annotation.PutMapping("/{orderId}")
    public AdminOrderDetailResponse revise(@PathVariable Long brandId, @PathVariable Long orderId,
                                           @Valid @RequestBody ReceiveOrderRequest request,
                                           @AuthenticationPrincipal ShopPrincipal principal) {
        reviseUseCase.revise(principal.toActor(), brandId, orderId, request.toCommand(), request.version());
        // 커밋 뒤 다시 읽어 올라간 version 을 돌려준다(저장 직후 객체는 flush 전 버전) — 이어서 또 고칠 때 거짓 충돌이 없게
        return AdminOrderDetailResponse.from(managementUseCase.get(principal.toActor(), brandId, orderId),
            handOffUseCase.testPaymentEnabled(), now());
    }

    /** 발주된 주문 배송지·빈소/호실 수정(#1196): 온우림에 먼저 반영. 배송완료·취소면 409 SHOP_ORDER_039, 버전이 다르면 409 SHOP_ORDER_027 */
    @org.springframework.web.bind.annotation.PutMapping("/{orderId}/delivery")
    public com.greenlink.shop.adapter.in.web.dto.ChangeDeliveryResponse changeDelivery(
        @PathVariable Long brandId, @PathVariable Long orderId,
        @Valid @RequestBody com.greenlink.shop.adapter.in.web.dto.ChangeDeliveryRequest request,
        @AuthenticationPrincipal ShopPrincipal principal) {
        var changed = deliveryChangeUseCase.changeDelivery(principal.toActor(), brandId, orderId, request.deliveryPlace(),
            request.addressDetail(), request.version());
        // 커밋 뒤 다시 읽어 올라간 version 을 돌려준다(revise 와 같은 이유)
        return new com.greenlink.shop.adapter.in.web.dto.ChangeDeliveryResponse(
            AdminOrderDetailResponse.from(managementUseCase.get(principal.toActor(), brandId, orderId),
                handOffUseCase.testPaymentEnabled(), now()), changed.changes(), changed.vendorAccepted());
    }

    @PostMapping("/{orderId}/status")
    public AdminOrderDetailResponse changeStatus(@PathVariable Long brandId, @PathVariable Long orderId,
                                                 @jakarta.validation.Valid @org.springframework.web.bind.annotation.RequestBody
                                                 com.greenlink.shop.adapter.in.web.dto.ChangeOrderStatusRequest request,
                                                 @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminOrderDetailResponse.from(statusChangeUseCase.change(principal.toActor(), brandId, orderId,
            request.change(), request.reason()), handOffUseCase.testPaymentEnabled(), now());
    }

    /** 주문 이력(#1091): 이 주문의 접수·확인·상태 변경·재발주 기록, 시간순 */
    @GetMapping("/{orderId}/history")
    public java.util.List<com.greenlink.shop.adapter.in.web.dto.OrderHistoryResponse> history(
        @PathVariable Long brandId, @PathVariable Long orderId, @AuthenticationPrincipal ShopPrincipal principal) {
        return statusChangeUseCase.history(principal.toActor(), brandId, orderId).stream()
            .map(com.greenlink.shop.adapter.in.web.dto.OrderHistoryResponse::from).toList();
    }

    @PostMapping("/{orderId}/check")
    public AdminOrderDetailResponse check(@PathVariable Long brandId, @PathVariable Long orderId,
                                          @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminOrderDetailResponse.from(checkUseCase.check(principal.toActor(), brandId, orderId),
            handOffUseCase.testPaymentEnabled(), now());
    }

    /**
     * 직원 주문 접수(#1079). 온우림으로 보내지 않는다. Idempotency-Key 가 같은 요청이 다시 오면 처음 만든 주문을 200 으로.
     */
    @PostMapping
    public ResponseEntity<AdminOrderDetailResponse> receive(@PathVariable Long brandId,
                                                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                                            @Valid @RequestBody ReceiveOrderRequest request,
                                                            @AuthenticationPrincipal ShopPrincipal principal) {
        ShopOrderIntakeUseCase.Result result = intakeUseCase.receive(principal.toActor(), brandId, request.toCommand(),
            idempotencyKey);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
            .body(AdminOrderDetailResponse.from(result.order(), handOffUseCase.testPaymentEnabled(), now()));
    }

    /** 신규 주문 팝업 고객 검색(#1081). 주문 관리 권한만으로 쓴다 */
    @GetMapping("/intake/customers")
    public java.util.List<IntakeCustomerOption> intakeCustomers(@PathVariable Long brandId,
                                                                @RequestParam(required = false) String q,
                                                                @AuthenticationPrincipal ShopPrincipal principal) {
        return intakeLookup.customers(principal.toActor(), brandId, q);
    }

    /** 신규 주문 팝업에서 고른 고객의 결제조건·메모·최근 주문·상품별 최근 판매가(#1097) */
    @GetMapping("/intake/customers/{customerId}")
    public com.greenlink.shopcore.application.order.dto.IntakeCustomerContext intakeCustomerContext(
            @PathVariable Long brandId, @PathVariable Long customerId,
            @AuthenticationPrincipal ShopPrincipal principal) {
        return intakeLookup.customerContext(principal.toActor(), brandId, customerId);
    }

    /** 신규 주문 팝업 자체 상품 검색(#1099). 사용 중인 상품만, 상품 관리 메뉴 권한 없이 쓴다 */
    @GetMapping("/intake/own-products")
    public java.util.List<com.greenlink.shopcore.application.order.dto.IntakeOwnProductOption> intakeOwnProducts(
            @PathVariable Long brandId, @RequestParam(required = false) String q,
            @AuthenticationPrincipal ShopPrincipal principal) {
        return intakeLookup.ownProducts(principal.toActor(), brandId, q);
    }

    /** 신규 주문 팝업 판매 상품 검색(#1081). 숨긴 상품도 포함 */
    @GetMapping("/intake/products")
    public java.util.List<IntakeProductOption> intakeProducts(@PathVariable Long brandId,
                                                              @RequestParam(required = false) String q,
                                                              @AuthenticationPrincipal ShopPrincipal principal) {
        return intakeLookup.products(principal.toActor(), brandId, q);
    }

    @GetMapping("/{orderId}")
    public AdminOrderDetailResponse get(@PathVariable Long brandId, @PathVariable Long orderId,
                                        @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminOrderDetailResponse.from(managementUseCase.get(principal.toActor(), brandId, orderId),
            handOffUseCase.testPaymentEnabled(), now());
    }

    /** 결제 완료로 처리(테스트) → 바로 온우림 발주. 슈퍼관리자 + 개발 서버 설정일 때만. */
    @PostMapping("/{orderId}/test-payment")
    public AdminOrderDetailResponse testPayment(@PathVariable Long brandId, @PathVariable Long orderId,
                                                @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminOrderDetailResponse.from(handOffUseCase.markPaidForTest(principal.toActor(), brandId, orderId),
            handOffUseCase.testPaymentEnabled(), now());
    }

    /** 발주 실패 → 온우림 발주 다시 시도. 슈퍼관리자만. */
    @PostMapping("/{orderId}/retry-onurim")
    public AdminOrderDetailResponse retryOnurim(@PathVariable Long brandId, @PathVariable Long orderId,
                                                @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminOrderDetailResponse.from(handOffUseCase.retryFailed(principal.toActor(), brandId, orderId),
            handOffUseCase.testPaymentEnabled(), now());
    }

    /** 온우림에서 수주거절된 주문을 다시 발주할 수 있는 수주사(#1072). 금액은 온우림 결제 금액(수수료 포함). */
    @GetMapping("/{orderId}/vendor-candidates")
    public java.util.List<com.greenlink.shopcore.application.order.port.OnurimOrderGateway.VendorCandidate> vendorCandidates(
            @PathVariable Long brandId, @PathVariable Long orderId, @AuthenticationPrincipal ShopPrincipal principal) {
        return reassignUseCase.candidates(principal.toActor(), brandId, orderId);
    }

    /** 거절된 주문을 고른 수주사로 다시 발주(같은 온우림 주문, 발주대기로). */
    @PostMapping("/{orderId}/reassign")
    public AdminOrderDetailResponse reassign(@PathVariable Long brandId, @PathVariable Long orderId,
                                             @jakarta.validation.Valid @org.springframework.web.bind.annotation.RequestBody
                                             com.greenlink.shop.adapter.in.web.dto.ReassignOrderRequest request,
                                             @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminOrderDetailResponse.from(reassignUseCase.reassign(principal.toActor(), brandId, orderId,
            request.vendorCompanyId(), request.expectedTotalAmount()), handOffUseCase.testPaymentEnabled(), now());
    }

    /** 직원 발주 창(#1107): 빠진 필수값 + 배송 지역 수주사·그 수주사의 온우림 상품(발주가). */
    @GetMapping("/{orderId}/dispatch-options")
    public com.greenlink.shopcore.application.order.usecase.ShopOrderDispatchUseCase.DispatchOptions dispatchOptions(
            @PathVariable Long brandId, @PathVariable Long orderId, @AuthenticationPrincipal ShopPrincipal principal) {
        return dispatchUseCase.options(principal.toActor(), brandId, orderId);
    }

    /** 직원 발주 확정(#1107): 온우림에 발주 → 발주완료. 실패하면 미발주 그대로(다시 눌러도 온우림 주문은 하나). */
    @PostMapping("/{orderId}/dispatch")
    public AdminOrderDetailResponse dispatch(@PathVariable Long brandId, @PathVariable Long orderId,
                                             @jakarta.validation.Valid @org.springframework.web.bind.annotation.RequestBody
                                             com.greenlink.shop.adapter.in.web.dto.DispatchOrderRequest request,
                                             @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminOrderDetailResponse.from(dispatchUseCase.dispatch(principal.toActor(), brandId, orderId,
            request.toCommand()), handOffUseCase.testPaymentEnabled(), now());
    }
}
