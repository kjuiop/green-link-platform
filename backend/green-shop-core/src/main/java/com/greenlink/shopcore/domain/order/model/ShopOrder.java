package com.greenlink.shopcore.domain.order.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public class ShopOrder {

    public static final int MAX_ITEMS = 10;
    private static final int NAME_MAX = 50;
    private static final int ADDRESS_MAX = 200;
    private static final int RIBBON_MAX = 100;
    private static final int PLACE_MAX = 100;
    private static final int SIDO_MAX = 20;
    private static final int SIGUNGU_MAX = 30;
    private static final int MEMO_MAX = 500;
    private static final java.util.Set<String> EVENT_KINDS = java.util.Set.of("FUNERAL", "WEDDING", "OTHER");
    private static final Pattern PHONE = Pattern.compile("^01[016789]\\d{7,8}$");
    /** 직원 접수: 휴대폰·유선(02-555-1234, 031-…, 1588-…) 모두. 숫자만 8~11자리 */
    private static final Pattern ANY_PHONE = Pattern.compile("^\\d{8,11}$");
    private static final int CARD_MAX = 500;
    private static final int VENDOR_MEMO_MAX = 500;
    private static final int INTERNAL_MEMO_MAX = 1000;
    private static final int ADJUSTMENT_REASON_MAX = 100;
    private static final int IDEMPOTENCY_KEY_MAX = 64;
    private static final long AMOUNT_MAX = 100_000_000L;
    private static final int TIME_CUSTOM_MAX = 100;
    private static final Pattern RECEIPT_MOBILE = Pattern.compile("^01\\d{8,9}$");
    private static final Pattern RECEIPT_BIZ_NO = Pattern.compile("^\\d{10}$");
    private static final ShopErrorCode INTAKE = ShopErrorCode.ORDER_INTAKE_INVALID;

    private Long id;
    private Long version;
    private String orderNo;
    private Long brandId;
    private Long companyId;
    private ShopOrderStatus status;
    private ShopOrderDetails details;
    private long totalAmount;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
    private List<ShopOrderItem> items;
    private OnurimHandOff handOff = OnurimHandOff.NONE;
    private OnurimProgress progress = OnurimProgress.NONE;
    /** 고객(보내는 분 휴대폰 기준). 고객 기능 전 주문은 백필 SQL 전까지 null */
    private Long customerId;
    /** 결제 승인 정보(토스). 결제 전·테스트 결제는 null */
    private ShopOrderPayment payment;
    /** 접수 정보(경로·담당자·메모 등). AI flower 주문은 aiFlower() */
    private ShopOrderIntake intake = ShopOrderIntake.aiFlower();
    /** 고객 주문 상태(직원 축) */
    private ShopCustomerOrderStatus orderStatus = ShopCustomerOrderStatus.RECEIVED;
    /** 직원이 확인한 시각. null 이면 미확인(쇼핑몰·AI flower 로 들어온 주문) */
    private LocalDateTime checkedAt;
    private String checkedByName;
    /**
     * 이번에 직원이 수정했다(#1093). 영속 계층이 상품 줄을 지우고 다시 넣고, 고객 연결을 null 포함 그대로 반영하는 표시 — 저장하지 않는다
     */
    private boolean revised;
    /** 이번에 직원이 고객 연결을 해제했다(#1144). 영속 계층이 고객 null 을 반영하는 표시 — 저장하지 않는다 */
    private boolean customerUnlinked;
    /** 이번에 상품 줄을 바꿨다(직원 발주 확정 #1107 — 줄마다 온우림 상품 매핑). 영속 계층이 줄을 다시 넣는 표시 — 저장하지 않는다 */
    private boolean itemsReplaced;
    /** 지금 연결된 온우림 주문의 참조번호(externalRef). null 이면 주문번호(처음 발주). 온우림 취소 후 다시 발주하면 주문번호-2… (#1109) */
    private String onurimRef;
    /** 지금 연결된 온우림 발주 금액(원가, #1111). 발주·다시 발주는 줄 발주가 합, 다른 수주사 재발주는 그때 낸 금액. null(기존 주문)이면 줄 합 */
    private Long onurimAmount;

    private ShopOrder() {}

    /** 저장된 접수 정보·고객 주문 상태·확인 여부를 붙인다(영속 계층 복원용). */
    public ShopOrder withIntake(ShopOrderIntake restored, ShopCustomerOrderStatus restoredStatus,
                                LocalDateTime restoredCheckedAt, String restoredCheckedByName) {
        this.intake = restored == null ? ShopOrderIntake.aiFlower() : restored;
        this.orderStatus = restoredStatus == null ? ShopCustomerOrderStatus.RECEIVED : restoredStatus;
        this.checkedAt = restoredCheckedAt;
        this.checkedByName = restoredCheckedByName;
        return this;
    }

    /** 미확인: 직원이 아직 열어 확인하지 않은 주문. 결제 전·만료 AI flower 주문은 아직 처리할 주문이 아니라 빼 둔다. */
    public boolean isUnchecked() {
        return checkedAt == null && status != ShopOrderStatus.PAYMENT_PENDING && status != ShopOrderStatus.EXPIRED;
    }

    /**
     * 직원이 주문을 확인했다(#1085). 미확인이면 확인자·시각을 남기고 true.
     * 이미 확인된 주문은 그대로 두고 false(두 사람이 같이 눌러도 오류 아님). 결제 전·만료 주문은 확인할 주문이 아니다.
     */
    public boolean check(String byName, LocalDateTime now) {
        if (status == ShopOrderStatus.PAYMENT_PENDING || status == ShopOrderStatus.EXPIRED) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_CHECK_NOT_ALLOWED);
        }
        if (checkedAt != null) {
            return false;
        }
        checkedAt = now;
        checkedByName = byName == null || byName.isBlank() ? null : byName.strip();
        return true;
    }

    /**
     * 직원이 고객 주문 상태를 바꾼다(#1091). 발주 상태는 바꾸지 않는다.
     * <pre>
     * HOLD     접수 → 보류
     * RESUME   보류 → 접수
     * COMPLETE 접수 → 완료 — 미발주·발주완료만(발주 대기·실패는 아직 끝난 주문이 아님)
     * CANCEL   접수·보류 → 취소 — 미발주 또는 온우림에서 취소된 발주(#1109). 결제된 주문은 환불이 필요해 아직 안 됨
     * </pre>
     * 결제 전·만료 주문, 완료·취소된 주문, 규칙 밖 변경은 거부한다.
     */
    public void changeStatus(ShopOrderStatusChange change) {
        if (status == ShopOrderStatus.PAYMENT_PENDING || status == ShopOrderStatus.EXPIRED || change == null) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_STATUS_CHANGE_NOT_ALLOWED);
        }
        switch (change) {
            case HOLD -> {
                requireOrderStatus(ShopCustomerOrderStatus.RECEIVED);
                orderStatus = ShopCustomerOrderStatus.ON_HOLD;
            }
            case RESUME -> {
                requireOrderStatus(ShopCustomerOrderStatus.ON_HOLD);
                orderStatus = ShopCustomerOrderStatus.RECEIVED;
            }
            case COMPLETE -> {
                requireOrderStatus(ShopCustomerOrderStatus.RECEIVED);
                if (status != ShopOrderStatus.NOT_DISPATCHED && status != ShopOrderStatus.ORDERED) {
                    throw new ShopBusinessException(ShopErrorCode.ORDER_STATUS_CHANGE_NOT_ALLOWED);
                }
                orderStatus = ShopCustomerOrderStatus.COMPLETED;
            }
            case CANCEL -> {
                if (orderStatus != ShopCustomerOrderStatus.RECEIVED && orderStatus != ShopCustomerOrderStatus.ON_HOLD) {
                    throw new ShopBusinessException(ShopErrorCode.ORDER_STATUS_CHANGE_NOT_ALLOWED);
                }
                // 발주된 주문은 온우림에서 취소된 뒤에만(#1109). 살아 있는 발주는 온우림에서 먼저 취소
                if (status == ShopOrderStatus.ORDERED && !isOnurimCancelled()) {
                    throw new ShopBusinessException(ShopErrorCode.ORDER_CANCEL_DISPATCHED);
                }
                if (status != ShopOrderStatus.NOT_DISPATCHED && !isOnurimCancelled()) {
                    throw new ShopBusinessException(ShopErrorCode.ORDER_CANCEL_PAID);
                }
                orderStatus = ShopCustomerOrderStatus.CANCELLED;
            }
        }
    }

    private void requireOrderStatus(ShopCustomerOrderStatus expected) {
        if (orderStatus != expected) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_STATUS_CHANGE_NOT_ALLOWED);
        }
    }

    /** 직원이 고객 연결을 해제한다(#1144). 다른 변경이 없어도 저장 때 고객 null 이 반영된다 */
    public ShopOrder unlinkCustomer() {
        this.customerId = null;
        this.customerUnlinked = true;
        return this;
    }

    /** 주문을 고객에 연결한다(접수 때, 영속 계층 복원 때). */
    public ShopOrder withCustomer(Long customerId) {
        this.customerId = customerId;
        return this;
    }

    /** 저장된 결제 정보를 붙인다(영속 계층 복원용). */
    public ShopOrder withPayment(ShopOrderPayment restored) {
        this.payment = restored;
        return this;
    }

    /** 이 결제 키로 이미 결제 완료된 주문인지(같은 결제 승인 요청이 다시 와도 한 번만 처리) */
    public boolean isPaidWith(String paymentKey) {
        return payment != null && paymentKey != null && paymentKey.equals(payment.paymentKey())
            && status != ShopOrderStatus.PAYMENT_PENDING && status != ShopOrderStatus.EXPIRED;
    }

    /** 결제 승인 완료. 규칙은 markPaid(now)와 같고 결제 정보를 남긴다. */
    public boolean markPaid(LocalDateTime now, ShopOrderPayment approved) {
        if (approved == null || !markPaid(now)) {
            return false;
        }
        this.payment = approved;
        return true;
    }

    /** 저장된 온우림 진행 상태를 붙인다(영속 계층 복원용). */
    public ShopOrder withProgress(OnurimProgress restored) {
        this.progress = restored == null ? OnurimProgress.NONE : restored;
        return this;
    }

    /** 온우림에서 확인한 진행 상태. 발주 완료 주문에만 반영한다. */
    public boolean applyProgress(OnurimProgress latest) {
        if (status != ShopOrderStatus.ORDERED || latest == null) {
            return false;
        }
        progress = latest;
        // 꽃집이 배송완료하면 고객 주문도 완료. 직원이 보류·취소해 둔 주문은 직원 판단에 맡긴다
        if (OnurimProgress.DELIVERED.equals(latest.status()) && orderStatus == ShopCustomerOrderStatus.RECEIVED) {
            orderStatus = ShopCustomerOrderStatus.COMPLETED;
        }
        return true;
    }

    /** 온우림에 진행 상태를 물어볼 때인가(발주 완료 + 끝나지 않음 + 마지막 확인 후 minInterval 지남). */
    public boolean needsProgressRefresh(LocalDateTime now, java.time.Duration minInterval) {
        return status == ShopOrderStatus.ORDERED && progress.needsRefresh(now, minInterval);
    }

    /**
     * 고객에게 보여줄 진행 단계. 거절·취소·발주 실패는 CHECKING("확인 중이에요, 곧 연락드릴게요") 로 묶어 내부 사정을 드러내지 않는다.
     */
    public CustomerProgress customerProgress() {
        return switch (status) {
            case PAYMENT_PENDING -> CustomerProgress.PAYMENT_PENDING;
            case EXPIRED -> CustomerProgress.EXPIRED;
            case PAID -> CustomerProgress.PAID;
            case ORDER_FAILED -> CustomerProgress.CHECKING;
            // 직원 접수 주문은 고객 화면(wreath)에서 조회하지 않지만 switch 를 채운다
            case NOT_DISPATCHED -> CustomerProgress.PAID;
            case ORDERED -> {
                String s = progress.status();
                if (OnurimProgress.ACCEPTED.equals(s)) yield CustomerProgress.PREPARING;
                if (OnurimProgress.DELIVERED.equals(s)) yield CustomerProgress.DELIVERED;
                if (OnurimProgress.REJECTED.equals(s) || OnurimProgress.CANCELLED.equals(s)) yield CustomerProgress.CHECKING;
                yield CustomerProgress.WAITING;
            }
        };
    }

    /** 운영자용 지연: 발주 완료인데 꽃집이 아직 배송 완료하지 않았고(수락 대기·준비 중·미확인) 배송 일시가 지났다. */
    public boolean isDelayed(LocalDateTime now) {
        if (status != ShopOrderStatus.ORDERED || !progress.isOpen()) {
            return false;
        }
        return details.deliveryAt() != null && details.deliveryAt().isBefore(now);
    }

    /** 저장된 발주 진행 상태를 붙인다(영속 계층 복원용). */
    public ShopOrder withHandOff(OnurimHandOff restored) {
        this.handOff = restored == null ? OnurimHandOff.NONE : restored;
        return this;
    }

    /** 결제 완료. 결제 대기이면서 기한 전일 때만 바뀐다(이미 결제됐거나 만료면 false). 바로 발주를 시도할 수 있게 다음 시도 시각 = 지금. */
    public boolean markPaid(LocalDateTime now) {
        if (status != ShopOrderStatus.PAYMENT_PENDING || isExpired(now)) {
            return false;
        }
        status = ShopOrderStatus.PAID;
        handOff = new OnurimHandOff(now, null, null, 0, now, null);
        return true;
    }

    public boolean isAwaitingOnurim() {
        return status == ShopOrderStatus.PAID;
    }

    /** 온우림 발주 성공. 결제 완료 상태에서만. */
    public boolean markOrdered(Long onurimOrderId, String onurimOrderNumber) {
        if (status != ShopOrderStatus.PAID) {
            return false;
        }
        status = ShopOrderStatus.ORDERED;
        onurimAmount = itemsOnurimTotal(items);
        handOff = new OnurimHandOff(handOff.paidAt(), onurimOrderId, onurimOrderNumber, handOff.attempts() + 1, null, null);
        return true;
    }

    /**
     * 발주 시도 실패. 다시 해 볼 만한 실패(연결·온우림 장애)이고 횟수가 남았으면 결제 완료로 두고 다음 시각을 미룬다.
     * 아니면 발주 실패 — 운영자가 확인한다.
     */
    public boolean markAttemptFailed(String reason, boolean retryable, LocalDateTime now, int maxAttempts,
                                     java.time.Duration retryDelay) {
        if (status != ShopOrderStatus.PAID) {
            return false;
        }
        int attempts = handOff.attempts() + 1;
        String trimmed = reason == null ? null : reason.substring(0, Math.min(reason.length(), 200));
        if (retryable && attempts < maxAttempts) {
            handOff = new OnurimHandOff(handOff.paidAt(), null, null, attempts, now.plus(retryDelay), trimmed);
            return true;
        }
        status = ShopOrderStatus.ORDER_FAILED;
        handOff = new OnurimHandOff(handOff.paidAt(), null, null, attempts, null, trimmed);
        return true;
    }

    /** 발주 실패 → 다시 시도(운영자). 횟수를 비우고 바로 시도한다. 실패 이유는 남겨 둔다. */
    public boolean retryOrder(LocalDateTime now) {
        if (status != ShopOrderStatus.ORDER_FAILED) {
            return false;
        }
        status = ShopOrderStatus.PAID;
        handOff = new OnurimHandOff(handOff.paidAt(), null, null, 0, now, handOff.failReason());
        return true;
    }

    /** companyId는 접수 시점 브랜드의 회사(온우림 발주사)를 복사한 값이다. 요청에서 받지 않는다. */
    public static ShopOrder place(Long brandId, Long companyId, String orderNo, ShopOrderDetails details,
                                  List<ShopOrderItem> items, LocalDateTime now, long expiryMinutes) {
        ShopOrderDetails normalized = normalize(details, now);
        validateItems(items);
        ShopOrder o = new ShopOrder();
        o.brandId = brandId;
        o.companyId = companyId;
        o.orderNo = orderNo;
        o.status = ShopOrderStatus.PAYMENT_PENDING;
        o.details = normalized;
        o.items = List.copyOf(items);
        o.totalAmount = items.stream().mapToLong(ShopOrderItem::getLineAmount).sum();
        o.createdAt = now;
        o.expiresAt = now.plusMinutes(expiryMinutes);
        return o;
    }

    /**
     * 직원 접수(shop-admin). 저장은 가볍게(설계 D3): 주문자·연락처(유선 가능)·받는 분·배송일시(오늘 이후)·장소명 또는 주소·상품 1줄+.
     * 행사·시도·시군구는 비워도 되고 온우림 발주 때 확인한다. 직원이 넣은 주문이라 처음부터 확인됨, 발주 상태는 미발주.
     */
    public static ShopOrder receive(Long brandId, Long companyId, String orderNo, ShopOrderDetails details,
                                    List<ShopOrderItem> items, ShopOrderIntake intake, LocalDateTime now) {
        ShopOrderIntake checked = normalizeIntake(intake, null);
        ShopOrderDetails normalized = normalizeReceived(applyTimeType(details, checked.timeType()), now);
        ShopOrderIntake checkedIntake = withEventAt(checked, eventAtFor(checked.timeType(), normalized.deliveryAt(), null));
        validateReceivedItems(items);
        long total = items.stream().mapToLong(ShopOrderItem::getLineAmount).sum() + checkedIntake.adjustmentAmount();
        if (total < 0) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
        }
        ShopOrder o = new ShopOrder();
        o.brandId = brandId;
        o.companyId = companyId;
        o.orderNo = orderNo;
        o.status = ShopOrderStatus.NOT_DISPATCHED;
        o.orderStatus = ShopCustomerOrderStatus.RECEIVED;
        o.details = normalized;
        o.items = List.copyOf(items);
        o.totalAmount = total;
        o.createdAt = now;
        o.expiresAt = null;
        o.intake = checkedIntake;
        o.checkedAt = now;
        o.checkedByName = checkedIntake.receivedByName();
        return o;
    }

    /** 직원이 수정할 수 있는 주문인가(#1093): 미발주 + 접수·보류. 발주된 주문 수정은 온우림 반영이 필요해 로드맵 8번 */
    public boolean isRevisable() {
        return status == ShopOrderStatus.NOT_DISPATCHED
            && (orderStatus == ShopCustomerOrderStatus.RECEIVED || orderStatus == ShopCustomerOrderStatus.ON_HOLD);
    }

    /**
     * 직원 접수 주문 수정(#1093). 검증은 접수와 같고, 배송일 "오늘 이후" 는 배송일을 바꿀 때만 본다.
     * 접수 담당자·멱등키·확인 여부·주문번호·상태는 그대로. 상품 줄은 통째로 바꾸고 합계를 다시 계산한다.
     * 바뀐 항목(이력용)을 돌려준다 — 비어 있으면 아무것도 바꾸지 않았다.
     */
    public List<String> revise(ShopOrderDetails newDetails, List<ShopOrderItem> newItems, ShopOrderIntake newIntake,
                               LocalDateTime now) {
        if (!isRevisable()) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_REVISE_NOT_ALLOWED);
        }
        LocalDateTime keepDeliveryAt = details.deliveryAt();
        ShopOrderIntake checked = normalizeIntake(new ShopOrderIntake(
            newIntake == null ? null : newIntake.channel(), intake.receivedByAdminId(), intake.receivedByName(),
            intake.eventAt(), newIntake == null ? null : newIntake.cardMessage(),
            newIntake == null ? null : newIntake.vendorMemo(), newIntake == null ? null : newIntake.internalMemo(),
            newIntake == null ? null : newIntake.paymentTerms(), newIntake == null ? 0 : newIntake.adjustmentAmount(),
            newIntake == null ? null : newIntake.adjustmentReason(), intake.idempotencyKey(),
            newIntake == null ? null : newIntake.deliveryTimeType(), newIntake == null ? null : newIntake.deliveryTimeCustom(),
            newIntake == null ? null : newIntake.cashReceiptType(), newIntake == null ? null : newIntake.cashReceiptNumber()),
            intake.paymentTerms());
        ShopOrderDetails d = normalizeReceived(applyTimeType(newDetails, checked.timeType()), now, keepDeliveryAt);
        // 예식·행사면 그 시각이 행사 시각. 아니면 예전 결혼식 '예식 일시' 칸 값(#1152 이전)만 그대로 둔다
        LocalDateTime legacyEventAt = intake.timeType().isEventStart() ? null : intake.eventAt();
        ShopOrderIntake in = withEventAt(checked, eventAtFor(checked.timeType(), d.deliveryAt(), legacyEventAt));
        validateReceivedItems(newItems);
        long total = newItems.stream().mapToLong(ShopOrderItem::getLineAmount).sum() + in.adjustmentAmount();
        if (total < 0) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
        }
        List<String> changes = RevisionDiff.of(this, d, newItems, in, total);
        if (changes.isEmpty()) {
            return changes;
        }
        details = d;
        intake = in;
        totalAmount = total;
        items = List.copyOf(newItems);
        revised = true;
        return changes;
    }

    /**
     * 출력 화면에서 [원본 주문에도 반영]한 리본·카드 문구(#1125, T-027). 주문 수정과 같이 발주 전(접수·보류)만.
     * 상품 줄은 건드리지 않는다. 바뀐 항목(감사 로그용)을 돌려준다 — 비어 있으면 그대로.
     */
    public List<String> changePrintTexts(String ribbonLeft, String ribbonRight, String cardMessage) {
        if (!isRevisable()) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_REVISE_NOT_ALLOWED);
        }
        String left = optional(ribbonLeft, RIBBON_MAX, ShopErrorCode.PRINT_INVALID);
        String right = optional(ribbonRight, RIBBON_MAX, ShopErrorCode.PRINT_INVALID);
        String card = optional(cardMessage, CARD_MAX, ShopErrorCode.PRINT_INVALID);
        List<String> changes = new java.util.ArrayList<>();
        if (!java.util.Objects.equals(left, details.ribbonLeft())) changes.add("리본 왼쪽");
        if (!java.util.Objects.equals(right, details.ribbonRight())) changes.add("리본 오른쪽");
        if (!java.util.Objects.equals(card, intake.cardMessage())) changes.add("카드 문구");
        if (changes.isEmpty()) {
            return changes;
        }
        ShopOrderDetails d = details;
        details = new ShopOrderDetails(d.ordererName(), d.ordererPhone(), d.receiverName(), d.receiverPhone(),
            d.deliveryAddress(), d.deliveryAddressDetail(), d.deliveryAt(), left, right, d.placeName(), d.sido(),
            d.sigungu(), d.eventKind(), d.memo());
        ShopOrderIntake i = intake;
        intake = new ShopOrderIntake(i.channel(), i.receivedByAdminId(), i.receivedByName(), i.eventAt(), card,
            i.vendorMemo(), i.internalMemo(), i.paymentTerms(), i.adjustmentAmount(), i.adjustmentReason(),
            i.idempotencyKey(), i.deliveryTimeType(), i.deliveryTimeCustom(), i.cashReceiptType(), i.cashReceiptNumber());
        return changes;
    }

    /**
     * 발주된 주문의 배송지·빈소/호실을 고칠 수 있나(#1196): 온우림 발주 중이고 배송완료·취소 전.
     * 온우림이 최종 판단(배송완료·취소면 거절)하고, 여기는 최근에 읽은 진행 상태로 먼저 거른다.
     */
    public boolean isDeliveryEditable() {
        if (status != ShopOrderStatus.ORDERED || orderStatus == ShopCustomerOrderStatus.CANCELLED) {
            return false;
        }
        String s = progress == null ? null : progress.status();
        return !OnurimProgress.DELIVERED.equals(s) && !OnurimProgress.CANCELLED.equals(s);
    }

    /** 온우림 꽃집이 이미 수락한 주문인가 — 배송지를 바꾸면 꽃집에 전화로도 알려야 한다(#1196) */
    public boolean isAcceptedByVendor() {
        return progress != null && OnurimProgress.ACCEPTED.equals(progress.status());
    }

    /**
     * 온우림에 반영한 배송지·빈소/호실을 주문에도 저장(#1196). 배송지는 화면의 한 칸(#1192) — 주소 칸에 두고 장소명은 비운다.
     * 바뀐 항목(감사 로그용)을 돌려준다 — 비어 있으면 그대로.
     */
    public List<String> changeDelivery(String deliveryPlace, String addressDetail) {
        if (!isDeliveryEditable()) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_DELIVERY_NOT_EDITABLE);
        }
        String address = optional(deliveryPlace, ADDRESS_MAX, ShopErrorCode.ORDER_DELIVERY_INVALID);
        if (address == null) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_DELIVERY_INVALID);
        }
        String detail = optional(addressDetail, ADDRESS_MAX, ShopErrorCode.ORDER_DELIVERY_INVALID);
        ShopOrderDetails d = details;
        List<String> changes = new java.util.ArrayList<>();
        if (!address.equals(d.deliveryPlace())) changes.add("배송지");
        if (!java.util.Objects.equals(detail, d.deliveryAddressDetail())) changes.add("빈소·호실");
        if (changes.isEmpty()) {
            return changes;
        }
        details = new ShopOrderDetails(d.ordererName(), d.ordererPhone(), d.receiverName(), d.receiverPhone(),
            address, detail, d.deliveryAt(), d.ribbonLeft(), d.ribbonRight(), null, d.sido(), d.sigungu(),
            d.eventKind(), d.memo());
        return changes;
    }

    public boolean isRevised() { return revised; }
    public boolean isCustomerUnlinked() { return customerUnlinked; }

    /** 상품 줄을 다시 저장해야 하나(직원 수정 또는 발주 확정 때 온우림 상품 매핑) */
    public boolean isItemsReplaced() { return revised || itemsReplaced; }

    /** 직원 발주 확정(#1107)을 할 수 있는 주문인가: 미발주 + 접수(보류·완료·취소는 안 됨). */
    public boolean isDispatchable() {
        return orderStatus == ShopCustomerOrderStatus.RECEIVED
            && (status == ShopOrderStatus.NOT_DISPATCHED || isOnurimCancelled());
    }

    /**
     * 직원이 발주했는데 온우림에서 취소된 주문(#1109) — 다시 발주하거나 고객 주문을 취소할 수 있다.
     * AI flower 주문은 결제가 있어 환불과 함께 다뤄야 하므로 넣지 않는다.
     */
    public boolean isOnurimCancelled() {
        return status == ShopOrderStatus.ORDERED && intake.channel() != OrderChannel.AI_FLOWER
            && OnurimProgress.CANCELLED.equals(progress.status());
    }

    /** 온우림 주문을 찾는 참조번호(externalRef). 처음 발주는 주문번호 */
    public String getOnurimRef() {
        return onurimRef != null ? onurimRef : orderNo;
    }

    /**
     * 지금까지 온우림에 보낸 참조번호, 최근 것부터(#1193). 처음 발주는 주문번호, 온우림 취소 후 다시 발주하면 주문번호-2, -3…
     * 온우림에 발주된 적 없으면 빈 목록.
     */
    public List<String> onurimRefs() {
        if (handOff == null || handOff.onurimOrderId() == null) {
            return List.of();
        }
        int seq = 1;
        if (onurimRef != null && onurimRef.startsWith(orderNo + "-")) {
            try {
                seq = Integer.parseInt(onurimRef.substring(orderNo.length() + 1));
            } catch (NumberFormatException e) {
                return List.of(getOnurimRef());
            }
        }
        List<String> refs = new java.util.ArrayList<>();
        for (int i = seq; i >= 2; i--) {
            refs.add(orderNo + "-" + i);
        }
        refs.add(orderNo);
        return refs;
    }

    /** 저장된 온우림 참조번호를 붙인다(영속 계층 복원용). */
    public ShopOrder withOnurimRef(String restored) {
        this.onurimRef = restored;
        return this;
    }

    /** 저장된 온우림 발주 금액을 붙인다(영속 계층 복원용) */
    public ShopOrder withOnurimAmount(Long restored) {
        this.onurimAmount = restored;
        return this;
    }

    /** 다른 수주사로 재발주하며 온우림에 낸 금액(#1111 원가). 발주된 주문에서만 */
    public boolean markReassigned(long amount) {
        if (status != ShopOrderStatus.ORDERED || amount < 0) {
            return false;
        }
        onurimAmount = amount;
        return true;
    }

    /** 저장된 온우림 발주 금액(null 이면 기존 주문 — 줄 합으로 대신) */
    public Long getOnurimAmount() {
        return onurimAmount;
    }

    /** 원가로 쓸 온우림 발주 금액 */
    public long getOnurimCost() {
        return onurimAmount != null ? onurimAmount : itemsOnurimTotal(items);
    }

    private static long itemsOnurimTotal(List<ShopOrderItem> lines) {
        return lines == null ? 0 : lines.stream()
            .mapToLong(i -> i.getOnurimPrice() == null ? 0 : i.getOnurimPrice() * i.getQuantity()).sum();
    }

    /**
     * 이번 발주에 쓸 참조번호(#1109). 미발주면 주문번호, 온우림 취소 후 다시 발주면 주문번호-2, -3 …
     * 온우림은 같은 참조번호를 한 번만 만들기 때문에 취소된 주문을 다시 보내려면 새 번호가 필요하다.
     */
    public String nextOnurimRef() {
        if (status == ShopOrderStatus.NOT_DISPATCHED) {
            return orderNo;
        }
        int seq = 1;
        if (onurimRef != null && onurimRef.startsWith(orderNo + "-")) {
            try {
                seq = Integer.parseInt(onurimRef.substring(orderNo.length() + 1));
            } catch (NumberFormatException e) {
                seq = 1;
            }
        }
        return orderNo + "-" + (seq + 1);
    }

    /**
     * 온우림 발주 때 필수값(설계 D3: 저장은 가볍게, 발주 때 엄격하게) 중 빠진 항목 이름. 비어 있으면 발주할 수 있다.
     * 온우림 발주 API 필수: 시도·시군구·주소(= 배송지, #1192)·주문자 연락처·받는 분. 행사 종류는 온우림 사진 발송 규칙(결혼식 예약)에 쓴다.
     */
    public List<String> missingForDispatch() {
        List<String> missing = new java.util.ArrayList<>();
        ShopOrderDetails d = details;
        if (isBlank(d.sido())) missing.add("시도");
        // 세종은 시군구가 없다(온우림 '세종시' 하나)
        if (isBlank(d.sigungu()) && !com.greenlink.shopcore.domain.vendorregion.model.RegionNames.isSejong(d.sido())) {
            missing.add("시군구");
        }
        if (isBlank(d.eventKind())) missing.add("행사 종류");
        // 배송지 한 칸(#1192): 장소명만 있어도 발주한다(온우림 주소 칸에 그 글자를 보낸다)
        if (isBlank(d.deliveryAddress()) && isBlank(d.placeName())) missing.add("배송지");
        if (isBlank(d.receiverName())) missing.add("받는 분");
        if (isBlank(d.ordererName())) missing.add("주문자");
        if (isBlank(d.ordererPhone())) missing.add("주문자 연락처");
        return missing;
    }

    /**
     * 온우림 발주 성공 → 발주완료(#1107). 미발주 또는 온우림 취소 주문(다시 발주, #1109)에서만 바뀐다
     * (그사이 다른 요청이 먼저 기록했으면 false). ref: 이번에 보낸 참조번호.
     * 그사이 직원이 보류했어도 온우림 주문은 이미 생겼으니 기록한다. 상품 줄은 온우림 상품을 매핑한 줄로 바꾼다
     * (고객 쪽 상품명·판매가는 그대로). 진행 상태는 발주대기로 두고 다음 진행 조회가 바로 확인한다.
     */
    public boolean markDispatched(List<ShopOrderItem> mapped, String ref, Long onurimOrderId, String onurimOrderNumber,
                                  String vendorName, LocalDateTime now) {
        if (status != ShopOrderStatus.NOT_DISPATCHED && !isOnurimCancelled()) {
            return false;
        }
        if (ref == null || ref.isBlank()) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_DISPATCH_INVALID);
        }
        if (mapped == null || mapped.size() != items.size()
            || mapped.stream().anyMatch(i -> i.getOnurimProductId() == null || i.getVendorCompanyId() == null)) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_DISPATCH_INVALID);
        }
        status = ShopOrderStatus.ORDERED;
        onurimRef = ref.equals(orderNo) ? null : ref;
        items = List.copyOf(mapped);
        itemsReplaced = true;
        onurimAmount = itemsOnurimTotal(items);
        handOff = new OnurimHandOff(null, onurimOrderId, onurimOrderNumber, 1, null, null);
        progress = new OnurimProgress(OnurimProgress.PENDING, null, null, null, vendorName);
        return true;
    }

    private static boolean isBlank(String v) {
        return v == null || v.isBlank();
    }

    private static ShopOrderDetails normalizeReceived(ShopOrderDetails d, LocalDateTime now) {
        return normalizeReceived(d, now, null);
    }

    /** keepDeliveryAt: 수정 때 원래 배송일 — 그대로면 지난 날짜여도 통과(메모만 고치는 경우) */
    private static ShopOrderDetails normalizeReceived(ShopOrderDetails d, LocalDateTime now, LocalDateTime keepDeliveryAt) {
        if (d == null) {
            throw new ShopBusinessException(INTAKE);
        }
        String ordererPhone = normalizePhone(d.ordererPhone());
        String receiverPhone = normalizePhone(d.receiverPhone());
        if (!ANY_PHONE.matcher(ordererPhone).matches() || (!receiverPhone.isEmpty() && !ANY_PHONE.matcher(receiverPhone).matches())) {
            throw new ShopBusinessException(INTAKE);
        }
        String eventKind = optional(d.eventKind(), 20, INTAKE);
        if (eventKind != null && !EVENT_KINDS.contains(eventKind)) {
            throw new ShopBusinessException(INTAKE);
        }
        // 오늘 안의 지난 시각은 허용(당일 접수를 늦게 입력하는 경우), 어제 이전은 거절
        if (d.deliveryAt() == null
            || (!d.deliveryAt().equals(keepDeliveryAt) && d.deliveryAt().isBefore(now.toLocalDate().atStartOfDay()))) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INTAKE_DELIVERY_AT_INVALID);
        }
        String placeName = optional(d.placeName(), PLACE_MAX, INTAKE);
        String address = optional(d.deliveryAddress(), ADDRESS_MAX, INTAKE);
        if (placeName == null && address == null) {
            throw new ShopBusinessException(INTAKE);
        }
        String sido = optional(d.sido(), SIDO_MAX, INTAKE);
        return new ShopOrderDetails(
            required(d.ordererName(), NAME_MAX, INTAKE), ordererPhone,
            required(d.receiverName(), NAME_MAX, INTAKE), receiverPhone.isEmpty() ? null : receiverPhone,
            address, optional(d.deliveryAddressDetail(), ADDRESS_MAX, INTAKE),
            d.deliveryAt(), optional(d.ribbonLeft(), RIBBON_MAX, INTAKE), optional(d.ribbonRight(), RIBBON_MAX, INTAKE),
            placeName,
            sido == null ? null : com.greenlink.shopcore.domain.vendorregion.model.RegionNames.normalizeSido(sido),
            optional(d.sigungu(), SIGUNGU_MAX, INTAKE), eventKind, optional(d.memo(), MEMO_MAX, INTAKE));
    }

    /** current: 수정 전 결제조건(접수면 null). 이전 결제조건(즉시결제·기타)은 그 값 그대로일 때만 받는다(#1138) */
    private static ShopOrderIntake normalizeIntake(ShopOrderIntake i, PaymentTerms current) {
        if (i == null || i.channel() == null || i.channel() == OrderChannel.AI_FLOWER
            || Math.abs(i.adjustmentAmount()) > AMOUNT_MAX) {
            throw new ShopBusinessException(INTAKE);
        }
        PaymentTerms terms = i.paymentTerms();
        if (terms != null && !terms.selectable() && terms != current) {
            throw new ShopBusinessException(INTAKE);
        }
        DeliveryTimeType timeType = DeliveryTimeType.orDefault(i.deliveryTimeType());
        String timeCustom = timeType == DeliveryTimeType.CUSTOM ? required(i.deliveryTimeCustom(), TIME_CUSTOM_MAX, INTAKE) : null;
        com.greenlink.shopcore.domain.customer.model.CashReceiptType receiptType = null;
        String receiptNumber = null;
        if (terms == PaymentTerms.CASH_RECEIPT) {
            receiptType = i.cashReceiptType();
            String digits = normalizePhone(i.cashReceiptNumber());
            if (!digits.isEmpty()) {
                // 번호는 구분이 있어야 하고, 소득공제는 휴대폰·지출증빙은 사업자번호(고객관리와 같은 규칙, #1138)
                Pattern rule = receiptType == com.greenlink.shopcore.domain.customer.model.CashReceiptType.INCOME_DEDUCTION
                    ? RECEIPT_MOBILE : RECEIPT_BIZ_NO;
                if (receiptType == null || !rule.matcher(digits).matches()) {
                    throw new ShopBusinessException(INTAKE);
                }
                receiptNumber = digits;
            }
        }
        return new ShopOrderIntake(i.channel(), i.receivedByAdminId(), optional(i.receivedByName(), NAME_MAX, INTAKE),
            i.eventAt(), optional(i.cardMessage(), CARD_MAX, INTAKE), optional(i.vendorMemo(), VENDOR_MEMO_MAX, INTAKE),
            optional(i.internalMemo(), INTERNAL_MEMO_MAX, INTAKE), i.paymentTerms(), i.adjustmentAmount(),
            optional(i.adjustmentReason(), ADJUSTMENT_REASON_MAX, INTAKE), optional(i.idempotencyKey(), IDEMPOTENCY_KEY_MAX, INTAKE),
            timeType, timeCustom, receiptType, receiptNumber);
    }

    /**
     * 배송시간 형식 적용(#1152, 온우림 기준). 시각 없는 형식(3시간이내·직접입력)은 배송일 00:00 으로 저장한다(정렬·날짜 검사용).
     * 결혼식은 온우림에 사진 예약 문자 시각이 필수라 시각 있는 형식(까지·예식·행사)만 받는다.
     */
    private static ShopOrderDetails applyTimeType(ShopOrderDetails d, DeliveryTimeType type) {
        if (d == null || type.hasTime()) {
            return d;
        }
        if (d.eventKind() != null && "WEDDING".equals(d.eventKind().trim())) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INTAKE_WEDDING_TIME_REQUIRED);
        }
        if (d.deliveryAt() == null) {
            return d;
        }
        return new ShopOrderDetails(d.ordererName(), d.ordererPhone(), d.receiverName(), d.receiverPhone(),
            d.deliveryAddress(), d.deliveryAddressDetail(), d.deliveryAt().toLocalDate().atStartOfDay(), d.ribbonLeft(),
            d.ribbonRight(), d.placeName(), d.sido(), d.sigungu(), d.eventKind(), d.memo());
    }

    /** 예식·행사면 입력 시각이 행사 시작 시각(요청서: 행사 시각을 따로 보존). 아니면 legacy(이전 '예식 일시' 칸 값) */
    private static LocalDateTime eventAtFor(DeliveryTimeType type, LocalDateTime deliveryAt, LocalDateTime legacy) {
        return type.isEventStart() ? deliveryAt : legacy;
    }

    private static ShopOrderIntake withEventAt(ShopOrderIntake i, LocalDateTime eventAt) {
        return new ShopOrderIntake(i.channel(), i.receivedByAdminId(), i.receivedByName(), eventAt, i.cardMessage(),
            i.vendorMemo(), i.internalMemo(), i.paymentTerms(), i.adjustmentAmount(), i.adjustmentReason(),
            i.idempotencyKey(), i.deliveryTimeType(), i.deliveryTimeCustom(), i.cashReceiptType(), i.cashReceiptNumber());
    }

    /**
     * 직원 접수 상품 줄: 1~MAX_ITEMS 줄, 같은 판매 설정·같은 자체 상품(#1099) 두 번 금지(수량으로).
     * 수주사가 섞여도 저장은 된다(발주 때 나눈다 — 로드맵 8번).
     */
    private static void validateReceivedItems(List<ShopOrderItem> items) {
        if (items == null || items.isEmpty() || items.size() > MAX_ITEMS) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
        }
        Set<Long> settingIds = new HashSet<>();
        Set<Long> ownIds = new HashSet<>();
        for (ShopOrderItem item : items) {
            if (!item.isDirect() && !settingIds.add(item.getSaleSettingId())) {
                throw new ShopBusinessException(ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
            }
            if (item.getOwnProductId() != null && !ownIds.add(item.getOwnProductId())) {
                throw new ShopBusinessException(ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
            }
        }
    }

    @SuppressWarnings("java:S107")
    public static ShopOrder restore(Long id, Long version, String orderNo, Long brandId, Long companyId,
                                    ShopOrderStatus status, ShopOrderDetails details, long totalAmount,
                                    LocalDateTime expiresAt, LocalDateTime createdAt, List<ShopOrderItem> items) {
        ShopOrder o = new ShopOrder();
        o.id = id;
        o.version = version;
        o.orderNo = orderNo;
        o.brandId = brandId;
        o.companyId = companyId;
        o.status = status;
        o.details = details;
        o.totalAmount = totalAmount;
        o.expiresAt = expiresAt;
        o.createdAt = createdAt;
        o.items = List.copyOf(items);
        return o;
    }

    public boolean isExpired(LocalDateTime now) {
        return expiresAt != null && !expiresAt.isAfter(now);
    }

    /** 결제대기이면서 만료 시각이 지났을 때만 만료로 바꾼다. 바뀌었으면 true. */
    public boolean expire(LocalDateTime now) {
        if (status != ShopOrderStatus.PAYMENT_PENDING || !isExpired(now)) {
            return false;
        }
        status = ShopOrderStatus.EXPIRED;
        orderStatus = ShopCustomerOrderStatus.CANCELLED;
        return true;
    }

    public boolean matchesOrdererPhone(String rawPhone) {
        return details.ordererPhone().equals(normalizePhone(rawPhone));
    }

    public static String normalizePhone(String raw) {
        return raw == null ? "" : raw.replaceAll("\\D", "");
    }

    private static ShopOrderDetails normalize(ShopOrderDetails d, LocalDateTime now) {
        String ordererPhone = normalizePhone(d.ordererPhone());
        String receiverPhone = normalizePhone(d.receiverPhone());
        // 받는 분 휴대폰은 선택(근조는 상주 번호를 모르는 경우가 많다). 적었으면 형식을 본다
        if (!PHONE.matcher(ordererPhone).matches() || (!receiverPhone.isEmpty() && !PHONE.matcher(receiverPhone).matches())) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INFO_INVALID);
        }
        // 온우림 발주 필수값(장소 이름·지역·행사 종류)은 shop 에서도 필수 — 빠진 주문은 꽃집에 넘길 수 없다
        String eventKind = required(d.eventKind(), 20);
        if (!EVENT_KINDS.contains(eventKind)) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INFO_INVALID);
        }
        String sido = required(d.sido(), SIDO_MAX);
        if (d.deliveryAt() == null || !d.deliveryAt().isAfter(now)) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_DELIVERY_AT_INVALID);
        }
        return new ShopOrderDetails(
            required(d.ordererName(), NAME_MAX), ordererPhone,
            required(d.receiverName(), NAME_MAX), receiverPhone.isEmpty() ? null : receiverPhone,
            required(d.deliveryAddress(), ADDRESS_MAX), optional(d.deliveryAddressDetail(), ADDRESS_MAX),
            d.deliveryAt(), optional(d.ribbonLeft(), RIBBON_MAX), optional(d.ribbonRight(), RIBBON_MAX),
            required(d.placeName(), PLACE_MAX),
            com.greenlink.shopcore.domain.vendorregion.model.RegionNames.normalizeSido(sido),
            required(d.sigungu(), SIGUNGU_MAX), eventKind, optional(d.memo(), MEMO_MAX));
    }

    private static void validateItems(List<ShopOrderItem> items) {
        if (items == null || items.isEmpty() || items.size() > MAX_ITEMS) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_ITEM_INVALID);
        }
        Set<Long> settingIds = new HashSet<>();
        Set<Long> vendors = new HashSet<>();
        for (ShopOrderItem item : items) {
            if (!settingIds.add(item.getSaleSettingId())) {
                throw new ShopBusinessException(ShopErrorCode.ORDER_ITEM_INVALID);
            }
            vendors.add(item.getVendorCompanyId());
        }
        if (vendors.size() > 1) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_VENDOR_MIXED);
        }
    }

    private static String required(String value, int max) {
        return required(value, max, ShopErrorCode.ORDER_INFO_INVALID);
    }

    private static String required(String value, int max, ShopErrorCode error) {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty() || v.length() > max) {
            throw new ShopBusinessException(error);
        }
        return v;
    }

    private static String optional(String value, int max) {
        return optional(value, max, ShopErrorCode.ORDER_INFO_INVALID);
    }

    private static String optional(String value, int max, ShopErrorCode error) {
        String v = value == null ? "" : value.trim();
        if (v.length() > max) {
            throw new ShopBusinessException(error);
        }
        return v.isEmpty() ? null : v;
    }

    public Long getId() { return id; }
    public Long getVersion() { return version; }
    public String getOrderNo() { return orderNo; }
    public Long getBrandId() { return brandId; }
    public Long getCompanyId() { return companyId; }
    public ShopOrderStatus getStatus() { return status; }
    public ShopOrderDetails getDetails() { return details; }
    public long getTotalAmount() { return totalAmount; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public Long getCustomerId() { return customerId; }
    public List<ShopOrderItem> getItems() { return items; }
    public OnurimHandOff getHandOff() { return handOff; }
    public OnurimProgress getProgress() { return progress; }
    public ShopOrderPayment getPayment() { return payment; }
    public ShopOrderIntake getIntake() { return intake; }
    public ShopCustomerOrderStatus getOrderStatus() { return orderStatus; }
    public LocalDateTime getCheckedAt() { return checkedAt; }
    public String getCheckedByName() { return checkedByName; }
}
