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

    private ShopOrder() {}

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
        String eventKind = optional(d.eventKind(), 20);
        if (eventKind != null && !EVENT_KINDS.contains(eventKind)) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INFO_INVALID);
        }
        String sido = optional(d.sido(), SIDO_MAX);
        if (d.deliveryAt() == null || !d.deliveryAt().isAfter(now)) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_DELIVERY_AT_INVALID);
        }
        return new ShopOrderDetails(
            required(d.ordererName(), NAME_MAX), ordererPhone,
            required(d.receiverName(), NAME_MAX), receiverPhone.isEmpty() ? null : receiverPhone,
            required(d.deliveryAddress(), ADDRESS_MAX), optional(d.deliveryAddressDetail(), ADDRESS_MAX),
            d.deliveryAt(), optional(d.ribbonLeft(), RIBBON_MAX), optional(d.ribbonRight(), RIBBON_MAX),
            optional(d.placeName(), PLACE_MAX),
            sido == null ? null : com.greenlink.shopcore.domain.vendorregion.model.RegionNames.normalizeSido(sido),
            optional(d.sigungu(), SIGUNGU_MAX), eventKind, optional(d.memo(), MEMO_MAX));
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
    public List<ShopOrderItem> getItems() { return items; }
}
