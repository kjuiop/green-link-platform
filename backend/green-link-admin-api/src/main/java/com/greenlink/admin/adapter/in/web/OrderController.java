package com.greenlink.admin.adapter.in.web;

import com.greenlink.admin.adapter.in.web.dto.CreateOrderRequest;
import com.greenlink.admin.adapter.in.web.dto.PreviewOrderAmountRequest;
import com.greenlink.admin.adapter.in.web.dto.PriceAdjustmentRequest;
import com.greenlink.admin.adapter.in.web.dto.ReasonRequest;
import com.greenlink.admin.adapter.in.web.dto.UpdateOrderRequest;
import com.greenlink.admin.adapter.in.web.dto.UpdateOrderStatusRequest;
import com.greenlink.core.application.common.dto.PageResult;
import com.greenlink.core.application.order.dto.CreateOrderCommand;
import com.greenlink.core.application.order.dto.OrderAmountPreview;
import com.greenlink.core.application.order.dto.OrderResult;
import com.greenlink.core.application.order.dto.UpdateOrderCommand;
import com.greenlink.core.application.orderhistory.dto.OrderHistoryResult;
import com.greenlink.core.domain.order.model.OrderSearchCondition;
import com.greenlink.core.application.order.dto.IdempotentOrderResult;
import com.greenlink.core.application.order.usecase.CreateOrderIdempotentlyUseCase;
import com.greenlink.core.application.order.usecase.CheckDuplicateOrderUseCase;
import com.greenlink.core.application.order.dto.DuplicateOrderCandidate;
import com.greenlink.admin.adapter.in.web.dto.DuplicateCheckRequest;
import com.greenlink.core.application.order.usecase.DeleteOrderUseCase;
import com.greenlink.core.application.order.usecase.GetOrderUseCase;
import com.greenlink.core.application.order.usecase.GetOrdersUseCase;
import com.greenlink.core.application.order.usecase.PreviewOrderAmountUseCase;
import com.greenlink.core.application.order.usecase.UpdateOrderStatusUseCase;
import com.greenlink.core.application.order.usecase.UpdateOrderUseCase;
import com.greenlink.core.application.orderhistory.usecase.GetOrderHistoryUseCase;
import com.greenlink.core.application.orderpriceadjustment.dto.PriceAdjustmentResult;
import com.greenlink.core.application.orderpriceadjustment.usecase.DecidePriceAdjustmentUseCase;
import com.greenlink.core.application.orderpriceadjustment.usecase.GetPriceAdjustmentsUseCase;
import com.greenlink.core.application.orderpriceadjustment.usecase.RequestPriceAdjustmentUseCase;
import com.greenlink.core.application.sms.usecase.SendDeliveryAlimtalkUseCase;
import com.greenlink.core.application.sms.usecase.SendDeliveryMmsUseCase;
import com.greenlink.core.domain.sms.model.SmsResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);

    private final GetOrdersUseCase getOrdersUseCase;
    private final GetOrderUseCase getOrderUseCase;
    private final CreateOrderIdempotentlyUseCase createOrderUseCase;
    private final UpdateOrderUseCase updateOrderUseCase;
    private final UpdateOrderStatusUseCase updateOrderStatusUseCase;
    private final DeleteOrderUseCase deleteOrderUseCase;
    private final GetOrderHistoryUseCase getOrderHistoryUseCase;
    private final SendDeliveryMmsUseCase sendDeliveryMmsUseCase;
    private final SendDeliveryAlimtalkUseCase sendDeliveryAlimtalkUseCase;
    private final RequestPriceAdjustmentUseCase requestPriceAdjustmentUseCase;
    private final DecidePriceAdjustmentUseCase decidePriceAdjustmentUseCase;
    private final GetPriceAdjustmentsUseCase getPriceAdjustmentsUseCase;
    private final PreviewOrderAmountUseCase previewOrderAmountUseCase;
    private final CheckDuplicateOrderUseCase checkDuplicateOrderUseCase;

    public OrderController(GetOrdersUseCase getOrdersUseCase,
                           GetOrderUseCase getOrderUseCase,
                           CreateOrderIdempotentlyUseCase createOrderUseCase,
                           UpdateOrderUseCase updateOrderUseCase,
                           UpdateOrderStatusUseCase updateOrderStatusUseCase,
                           DeleteOrderUseCase deleteOrderUseCase,
                           GetOrderHistoryUseCase getOrderHistoryUseCase,
                           SendDeliveryMmsUseCase sendDeliveryMmsUseCase,
                           SendDeliveryAlimtalkUseCase sendDeliveryAlimtalkUseCase,
                           RequestPriceAdjustmentUseCase requestPriceAdjustmentUseCase,
                           DecidePriceAdjustmentUseCase decidePriceAdjustmentUseCase,
                           GetPriceAdjustmentsUseCase getPriceAdjustmentsUseCase,
                           PreviewOrderAmountUseCase previewOrderAmountUseCase,
                           CheckDuplicateOrderUseCase checkDuplicateOrderUseCase) {
        this.getOrdersUseCase = getOrdersUseCase;
        this.getOrderUseCase = getOrderUseCase;
        this.createOrderUseCase = createOrderUseCase;
        this.updateOrderUseCase = updateOrderUseCase;
        this.updateOrderStatusUseCase = updateOrderStatusUseCase;
        this.deleteOrderUseCase = deleteOrderUseCase;
        this.getOrderHistoryUseCase = getOrderHistoryUseCase;
        this.sendDeliveryMmsUseCase = sendDeliveryMmsUseCase;
        this.sendDeliveryAlimtalkUseCase = sendDeliveryAlimtalkUseCase;
        this.requestPriceAdjustmentUseCase = requestPriceAdjustmentUseCase;
        this.decidePriceAdjustmentUseCase = decidePriceAdjustmentUseCase;
        this.getPriceAdjustmentsUseCase = getPriceAdjustmentsUseCase;
        this.previewOrderAmountUseCase = previewOrderAmountUseCase;
        this.checkDuplicateOrderUseCase = checkDuplicateOrderUseCase;
    }

    @GetMapping
    public ResponseEntity<PageResult<OrderResult>> getAll(
            Authentication auth,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long vendorId,
            @RequestParam(required = false) Long orderingCompanyId,
            @RequestParam(required = false) String orderNumber,
            @RequestParam(required = false) String productName,
            @RequestParam(required = false) String ordererName,
            @RequestParam(required = false) String deliveryDateFrom,
            @RequestParam(required = false) String deliveryDateTo,
            @RequestParam(required = false) String receiverName,
            @RequestParam(required = false) String messageStatus,
            @RequestParam(required = false) String ribbonLeft,
            @RequestParam(required = false) Boolean deleted,
            @RequestParam(required = false) String address,
            @RequestParam(required = false) String recipientName,
            @RequestParam(required = false) String vendorName,
            @RequestParam(required = false) String orderingCompanyName,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortDir,
            @RequestParam(required = false) String completedAtFrom,
            @RequestParam(required = false) String completedAtTo,
            @RequestParam(required = false) String view,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Long resolvedVendorId = vendorId;
        Long resolvedOrderingCompanyId = orderingCompanyId;
        Boolean resolvedDeleted = null;
        boolean isVendor = false;
        boolean isOrdering = false;
        boolean isSuperAdmin = false;

        if (auth != null && auth.isAuthenticated()) {
            boolean hasVendor = hasRole(auth, "ROLE_VENDOR");
            boolean hasOrdering = hasRole(auth, "ROLE_ORDERING");
            isVendor = hasVendor && (!hasOrdering || !"ORDERING".equalsIgnoreCase(view));
            isOrdering = hasOrdering && !isVendor;
            isSuperAdmin = hasRole(auth, "ROLE_SUPER_ADMIN");
            if (isVendor) {
                resolvedVendorId = Long.parseLong(String.valueOf(auth.getPrincipal()));
            } else if (isOrdering) {
                if (auth instanceof org.springframework.security.authentication.UsernamePasswordAuthenticationToken token
                        && token.getDetails() instanceof Long cid) {
                    resolvedOrderingCompanyId = cid;
                }
            }
            if (isSuperAdmin) {
                resolvedDeleted = deleted;
            }
        }
        String resolvedCompletedAtFrom = isSuperAdmin ? completedAtFrom : null;
        String resolvedCompletedAtTo = isSuperAdmin ? completedAtTo : null;
        OrderSearchCondition condition = OrderSearchCondition.of(
                status, resolvedVendorId, orderNumber, productName, ordererName,
                deliveryDateFrom, deliveryDateTo, resolvedOrderingCompanyId,
                receiverName, messageStatus, ribbonLeft, resolvedDeleted,
                address, recipientName, vendorName, orderingCompanyName, sortBy, sortDir,
                resolvedCompletedAtFrom, resolvedCompletedAtTo);
        boolean vendorView = isVendor || isSuperVendorView(auth, view);
        PageResult<OrderResult> result = vendorView
                ? getOrdersUseCase.getVendorOrdersPaged(condition, PageRequest.of(page, size))
                : getOrdersUseCase.getOrdersPaged(condition, PageRequest.of(page, size));
        if (isVendor) {
            List<OrderResult> masked = result.content().stream().map(OrderController::maskPhones).toList();
            result = new PageResult<>(masked, result.page(), result.size(), result.totalElements(), result.totalPages(), result.totalAmount());
        }
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderResult> getOne(@PathVariable Long id,
                                              @RequestParam(required = false) String view,
                                              Authentication auth) {
        OrderResult result = getOrderUseCase.getOrder(id, hasRole(auth, "ROLE_SUPER_ADMIN"));
        if (isVendorFor(auth, result)) return ResponseEntity.ok(maskPhones(result).toVendorView());
        if (isSuperVendorView(auth, view)) return ResponseEntity.ok(result.toVendorView());
        return ResponseEntity.ok(result);
    }

    @PostMapping
    public ResponseEntity<OrderResult> create(Authentication auth,
                                               @RequestHeader(value = "Idempotency-Key", required = false) String requestKey,
                                               @RequestBody @Valid CreateOrderRequest req) {
        Long orderingCompanyId = req.orderingCompanyId();
        if (auth != null && auth.isAuthenticated()
                && auth instanceof org.springframework.security.authentication.UsernamePasswordAuthenticationToken token
                && token.getDetails() instanceof Long cid) {
            orderingCompanyId = cid;
        }
        CreateOrderCommand cmd = req.toCommand(orderingCompanyId);
        // 같은 Idempotency-Key 재요청이면 새로 만들지 않고 기존 주문을 200 으로 돌려준다(응답 끊김 후 재시도·더블클릭)
        IdempotentOrderResult result = createOrderUseCase.create(cmd, requestKey);
        if (!result.replayed()) {
            // 주문은 이미 저장됐다 — 이력 기록 실패로 500 을 주면 사용자가 실패로 오해하므로 로그만 남긴다
            try {
                checkDuplicateOrderUseCase.recordIgnoredWarning(result.order().id(), req.similarOrderNumbers());
            } catch (RuntimeException e) {
                log.warn("비슷한 주문 경고 이력 기록 실패 orderId={}", result.order().id(), e);
            }
        }
        return ResponseEntity.status(result.replayed() ? HttpStatus.OK : HttpStatus.CREATED).body(result.order());
    }

    /** 저장 전 비슷한 주문(중복 의심) 확인. 같은 발주사 주문만 비교한다(#1062). */
    @PostMapping("/check-duplicate")
    public ResponseEntity<List<DuplicateOrderCandidate>> checkDuplicate(Authentication auth,
                                                                        @RequestBody @Valid DuplicateCheckRequest req) {
        Long orderingCompanyId;
        if (hasRole(auth, "ROLE_SUPER_ADMIN")) {
            orderingCompanyId = req.orderingCompanyId();
        } else if (hasRole(auth, "ROLE_ORDERING")
                && auth instanceof org.springframework.security.authentication.UsernamePasswordAuthenticationToken token
                && token.getDetails() instanceof Long cid) {
            orderingCompanyId = cid;
        } else {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(checkDuplicateOrderUseCase.check(req.toCommand(orderingCompanyId)));
    }

    @PostMapping("/amount-preview")
    public ResponseEntity<OrderAmountPreview> previewAmount(Authentication auth,
                                                            @RequestBody @Valid PreviewOrderAmountRequest req) {
        if (!hasRole(auth, "ROLE_SUPER_ADMIN")) {
            if (!hasRole(auth, "ROLE_ORDERING")) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            if (req.orderId() != null) {
                Long callerCompanyId = (auth instanceof org.springframework.security.authentication.UsernamePasswordAuthenticationToken token
                        && token.getDetails() instanceof Long cid) ? cid : null;
                if (callerCompanyId == null || !callerCompanyId.equals(getOrderUseCase.getOrder(req.orderId()).orderingCompanyId())) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
                }
            }
        }
        return ResponseEntity.ok(previewOrderAmountUseCase.preview(req.toCommand()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<OrderResult> update(Authentication auth,
                                              @PathVariable Long id,
                                              @RequestBody @Valid UpdateOrderRequest req) {
        UpdateOrderCommand cmd = req.toCommand();
        if (auth != null && auth.isAuthenticated()) {
            boolean isOrdering = hasRole(auth, "ROLE_ORDERING");
            if (hasRole(auth, "ROLE_VENDOR") && !isOrdering) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
            if (isOrdering) {
                OrderResult existing = getOrderUseCase.getOrder(id);
                Long callerCompanyId = (auth instanceof org.springframework.security.authentication.UsernamePasswordAuthenticationToken token
                        && token.getDetails() instanceof Long cid) ? cid : null;
                if (callerCompanyId == null || !callerCompanyId.equals(existing.orderingCompanyId())) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
                }
            }
        }
        return ResponseEntity.ok(updateOrderUseCase.updateOrder(id, cmd));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<OrderResult> updateStatus(Authentication auth,
                                                    @PathVariable Long id,
                                                    @RequestBody @Valid UpdateOrderStatusRequest req) {
        OrderResult result = updateOrderStatusUseCase.updateOrderStatus(id, req.action());
        if ("complete".equalsIgnoreCase(req.action())) {
            try {
                sendDeliveryMmsUseCase.send(id, req.photoUrls());
            } catch (Exception e) {
                // MMS 발송 실패는 배송완료 처리를 막지 않음
                log.warn("[배송완료 문자 발송 중 오류] orderId={} reason={}", id, SmsResult.reasonOf(e), e);
            }
            try {
                sendDeliveryAlimtalkUseCase.send(id);
            } catch (Exception e) {
                // 알림톡 발송 실패는 배송완료 처리를 막지 않음
                log.warn("[배송완료 알림톡 발송 중 오류] orderId={} reason={}", id, SmsResult.reasonOf(e), e);
            }
        }
        return ResponseEntity.ok(isVendorFor(auth, result) ? result.toVendorView() : result);
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<OrderHistoryResult>> getHistory(@PathVariable Long id,
                                                               @RequestParam(required = false) String view,
                                                               Authentication auth) {
        boolean isVendor = hasRole(auth, "ROLE_VENDOR")
                && (!hasRole(auth, "ROLE_ORDERING") || isVendorFor(auth, getOrderUseCase.getOrder(id)));
        boolean superVendorView = isSuperVendorView(auth, view);
        List<OrderHistoryResult> history = getOrderHistoryUseCase.getHistory(id);
        if (isVendor || superVendorView) {
            history = history.stream()
                    .map(h -> new OrderHistoryResult(h.id(), h.orderId(), h.action(),
                            hideFeeAmounts(isVendor ? maskPhone(h.detail()) : h.detail()),
                            h.actorCompany(), h.actorName(), h.actorAdminId(), h.createdAt()))
                    .toList();
        }
        return ResponseEntity.ok(history);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Authentication auth, @PathVariable Long id) {
        if (!hasRole(auth, "ROLE_SUPER_ADMIN")) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        deleteOrderUseCase.deleteOrder(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/price-adjustments")
    public ResponseEntity<PriceAdjustmentResult> requestPriceAdjustment(Authentication auth, @PathVariable Long id,
                                                                        @RequestBody @Valid PriceAdjustmentRequest req) {
        boolean superAdmin = hasRole(auth, "ROLE_SUPER_ADMIN");
        if (!superAdmin) {
            if (!hasRole(auth, "ROLE_ORDERING")) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            Long callerCompanyId = (auth instanceof org.springframework.security.authentication.UsernamePasswordAuthenticationToken token
                    && token.getDetails() instanceof Long cid) ? cid : null;
            if (callerCompanyId == null || !callerCompanyId.equals(getOrderUseCase.getOrder(id).orderingCompanyId())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(requestPriceAdjustmentUseCase.request(id, req.newTotalAmount(), req.reason(), superAdmin));
    }

    @PostMapping("/{id}/price-adjustments/{adjustmentId}/accept")
    public ResponseEntity<PriceAdjustmentResult> acceptPriceAdjustment(Authentication auth, @PathVariable Long id,
                                                                       @PathVariable Long adjustmentId) {
        boolean superAdmin = hasRole(auth, "ROLE_SUPER_ADMIN");
        if (!superAdmin && !isAssignedVendor(auth, id)) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        return ResponseEntity.ok(forViewer(auth, id, decidePriceAdjustmentUseCase.accept(id, adjustmentId, superAdmin)));
    }

    @PostMapping("/{id}/price-adjustments/{adjustmentId}/reject")
    public ResponseEntity<PriceAdjustmentResult> rejectPriceAdjustment(Authentication auth, @PathVariable Long id,
                                                                       @PathVariable Long adjustmentId,
                                                                       @RequestBody @Valid ReasonRequest req) {
        boolean superAdmin = hasRole(auth, "ROLE_SUPER_ADMIN");
        if (!superAdmin && !isAssignedVendor(auth, id)) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        return ResponseEntity.ok(forViewer(auth, id,
                decidePriceAdjustmentUseCase.reject(id, adjustmentId, req.reason(), superAdmin)));
    }

    @GetMapping("/{id}/price-adjustments")
    public ResponseEntity<List<PriceAdjustmentResult>> getPriceAdjustments(Authentication auth, @PathVariable Long id,
                                                                           @RequestParam(required = false) String view) {
        boolean superAdmin = hasRole(auth, "ROLE_SUPER_ADMIN");
        OrderResult order = getOrderUseCase.getOrder(id, superAdmin);
        if (!superAdmin && !canViewAdjustments(auth, order)) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        List<PriceAdjustmentResult> adjustments = getPriceAdjustmentsUseCase.getAdjustments(id);
        if (isVendorFor(auth, order) || isSuperVendorView(auth, view)) {
            Long fee = order.vendorFee();
            adjustments = adjustments.stream().map(a -> a.toVendorView(fee)).toList();
        }
        return ResponseEntity.ok(adjustments);
    }

    private boolean canViewAdjustments(Authentication auth, OrderResult order) {
        if (isVendorFor(auth, order)) {
            return order.vendorId() != null && order.vendorId().equals(Long.parseLong(String.valueOf(auth.getPrincipal())));
        }
        if (hasRole(auth, "ROLE_ORDERING")) {
            Long callerCompanyId = (auth instanceof org.springframework.security.authentication.UsernamePasswordAuthenticationToken token
                    && token.getDetails() instanceof Long cid) ? cid : null;
            return callerCompanyId != null && callerCompanyId.equals(order.orderingCompanyId());
        }
        return false;
    }

    private PriceAdjustmentResult forViewer(Authentication auth, Long orderId, PriceAdjustmentResult result) {
        if (!hasRole(auth, "ROLE_VENDOR")) return result;
        OrderResult order = getOrderUseCase.getOrder(orderId);
        if (!isVendorFor(auth, order)) return result;
        return result.toVendorView(order.vendorFee());
    }

    private boolean isAssignedVendor(Authentication auth, Long orderId) {
        if (!hasRole(auth, "ROLE_VENDOR")) return false;
        Long vendorId = getOrderUseCase.getOrder(orderId).vendorId();
        return vendorId != null && vendorId.equals(Long.parseLong(String.valueOf(auth.getPrincipal())));
    }

    /** 수주 capability가 있고, 발주 capability가 없거나(수주 전용) 이 주문의 배정 수주사일 때 수주 관점으로 본다. */
    private static boolean isVendorFor(Authentication auth, OrderResult order) {
        if (!hasRole(auth, "ROLE_VENDOR")) return false;
        if (!hasRole(auth, "ROLE_ORDERING")) return true;
        return order.vendorId() != null && order.vendorId().equals(Long.parseLong(String.valueOf(auth.getPrincipal())));
    }

    /** 수주목록 화면(view=VENDOR)에서는 슈퍼관리자도 수주사와 동일한 금액 시점으로 본다. */
    private static boolean isSuperVendorView(Authentication auth, String view) {
        return hasRole(auth, "ROLE_SUPER_ADMIN") && "VENDOR".equalsIgnoreCase(view);
    }

    private static boolean hasRole(Authentication auth, String role) {
        return auth != null && auth.isAuthenticated()
                && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(role));
    }

    private static String hideFeeAmounts(String detail) {
        if (detail == null || detail.isBlank()) return detail;
        String filtered = Arrays.stream(detail.split("\\n"))
                .filter(line -> !line.startsWith("상품금액:") && !line.startsWith("발주금액:"))
                .map(line -> line.startsWith("상품:") ? line.replaceAll("\\s\\d+x(\\d+)", " x$1") : line)
                .collect(Collectors.joining("\n"));
        return filtered.isBlank() ? "금액 정보 변경" : filtered;
    }

    private static String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) return phone;
        return phone.replaceAll("(\\d{2,3})-?(\\d{3,4})-?(\\d{4})", "$1-****-$3");
    }

    private static OrderResult maskPhones(OrderResult r) {
        return new OrderResult(
                r.id(), r.orderNumber(), r.vendorId(), r.vendorCompanyId(), r.vendorName(), r.vendorPhone(),
                r.orderingCompanyId(), r.orderingCompanyName(), r.orderingCompanyPhone(),
                r.status(), r.productId(), r.productName(), r.quantity(), r.amount(),
                r.extraCost(), r.totalAmount(), r.vendorFee(), r.items(), r.deliveryDate(), r.deliveryTimeType(), r.deliveryTimeHour(),
                r.deliveryTimeMinute(), r.deliveryTimeCustom(), r.address(), r.addressDetail(),
                r.eventType(), r.placeName(), r.roomName(), r.eventInfo(),
                r.ribbonLeft(), r.ribbonRight(), r.ribbonExtras(),
                r.ordererName(), maskPhone(r.ordererPhone()),
                r.recipientName(), r.recipientPhone(),
                r.sendPhotoToOrderer(), r.sendPhotoToRecipient(),
                r.messageSchedule(), r.scheduledMessageHour(), r.scheduledMessageMinute(),
                r.adminMemo(), r.vendorMemo(), r.acceptedAt(), r.completedAt(),
                r.createdAt(), r.messageStatus(), r.referencePhotoCount(),
                r.hasReceipt(), r.receiptReceiverName(), r.receiptReceiverRelation(),
                r.isDeleted(), r.messageSentAt(),
                r.createdByAdminId(), r.updatedByAdminId(),
                r.isDelayed(), r.photoToken(),
                r.adjustAmount(), r.pendingAdjustment()
        );
    }
}
