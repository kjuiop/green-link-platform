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

    private ShopOrder() {}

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
        return !expiresAt.isAfter(now);
    }

    /** 결제대기이면서 만료 시각이 지났을 때만 만료로 바꾼다. 바뀌었으면 true. */
    public boolean expire(LocalDateTime now) {
        if (status != ShopOrderStatus.PAYMENT_PENDING || !isExpired(now)) {
            return false;
        }
        status = ShopOrderStatus.EXPIRED;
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
        String v = value == null ? "" : value.trim();
        if (v.isEmpty() || v.length() > max) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INFO_INVALID);
        }
        return v;
    }

    private static String optional(String value, int max) {
        String v = value == null ? "" : value.trim();
        if (v.length() > max) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INFO_INVALID);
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
}
