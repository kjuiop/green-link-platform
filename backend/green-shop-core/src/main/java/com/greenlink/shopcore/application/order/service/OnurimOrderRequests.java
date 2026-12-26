package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.order.dto.OnurimOrderRequest;
import com.greenlink.shopcore.domain.order.model.DeliveryTimeType;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.vendorregion.model.RegionNames;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * shop 주문 → 온우림 발주 요청(온우림 표기). AI flower 자동 발주(#953)와 직원 발주 확정(#1107)이 같이 쓴다.
 * 온우림에는 발주가·수량과 꽃집이 알아야 할 정보만 보낸다 — 판매가·조정금액·내부 메모는 보내지 않는다(결정 6).
 */
final class OnurimOrderRequests {

    /** 결혼식 배송 완료 사진은 배송 일시 30분 전에 예약 발송 — 온우림 규칙(결혼식은 예약 발송 필수), 사용자 결정(#955). */
    static final Duration WEDDING_PHOTO_LEAD = Duration.ofMinutes(30);
    /** 배송시간이 '예식'이면 예식 1시간 전 — 온우림 발주 화면이 예식을 고르면 자동으로 잡는 값과 같다(#1152) */
    static final Duration CEREMONY_PHOTO_LEAD = Duration.ofHours(1);
    static final int VENDOR_MEMO_MAX = 500;

    private static final Map<String, String> EVENT_TYPE = Map.of("FUNERAL", "장례식", "WEDDING", "결혼식");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH");
    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("mm");

    private OnurimOrderRequests() {}

    /** AI flower 주문. 넘길 수 없는 주문(지역·장소 없음 등 예전 주문)은 IllegalStateException(이유). 고객 메모를 꽃집에 전달. */
    static OnurimOrderRequest forAiFlower(ShopOrder order) {
        ShopOrderDetails d = order.getDetails();
        // 직원이 배송지 한 칸으로 고친 주문(#1192)은 장소명이 비어 있고 주소 칸에 배송지가 있다
        if (isBlank(d.sido()) || isBlank(d.sigungu()) || isBlank(d.deliveryPlace()) || order.getItems().isEmpty()) {
            throw new IllegalStateException("지역·장소 이름이 없는 주문이라 온우림에 보낼 수 없어요");
        }
        return build(order, order.getOrderNo(), order.getItems(), address(d), placeName(d), d.memo());
    }

    /**
     * 직원 접수 주문(#1107). 필수값은 호출 전에 {@link ShopOrder#missingForDispatch()} 로 확인한다.
     * 꽃집에는 수주사 전달 메모 + 카드 문구만(온우림 요청에 카드 칸이 없다). 고객 요청 메모·내부 메모는 보내지 않는다.
     * mapped: 줄마다 온우림 상품을 매핑한 상품 줄({@link ShopOrderItem#dispatchAs}).
     * externalRef: 이번 발주 참조번호({@link ShopOrder#nextOnurimRef()}) — 온우림 취소 후 다시 발주면 주문번호-2…
     */
    static OnurimOrderRequest forStaff(ShopOrder order, String externalRef, List<ShopOrderItem> mapped) {
        ShopOrderDetails d = order.getDetails();
        return build(order, externalRef, mapped, address(d), placeName(d), staffVendorMemo(order.getIntake()));
    }

    /** 온우림 주소(필수) = 배송지(#1192). 주소가 없으면(장소명만 있는 예전 주문) 장소명을 주소로 보낸다 */
    static String address(ShopOrderDetails d) {
        return isBlank(d.deliveryAddress()) ? d.placeName() : d.deliveryAddress();
    }

    /** 온우림 장소 칸. 장소명을 주소로 보냈거나 장소명이 없으면 비워 두 번 찍히지 않게 한다 */
    static String placeName(ShopOrderDetails d) {
        return isBlank(d.deliveryAddress()) || d.placeName() == null ? "" : d.placeName();
    }

    static String staffVendorMemo(ShopOrderIntake in) {
        String memo = isBlank(in.vendorMemo()) ? "" : in.vendorMemo().strip();
        if (!isBlank(in.cardMessage())) {
            memo = (memo.isEmpty() ? "" : memo + "\n") + "[카드] " + in.cardMessage().strip();
        }
        if (memo.isEmpty()) {
            return null;
        }
        return memo.length() > VENDOR_MEMO_MAX ? memo.substring(0, VENDOR_MEMO_MAX) : memo;
    }

    private static OnurimOrderRequest build(ShopOrder order, String externalRef, List<ShopOrderItem> items, String address,
                                            String placeName, String vendorMemo) {
        ShopOrderDetails d = order.getDetails();
        LocalDateTime at = d.deliveryAt();
        String eventType = EVENT_TYPE.getOrDefault(d.eventKind(), "기타");
        boolean wedding = "결혼식".equals(eventType);
        DeliveryTimeType timeType = order.getIntake().timeType();
        // 예식이면 결혼식이 아니어도 온우림 화면처럼 예약 발송(예식 1시간 전)
        boolean scheduled = wedding || timeType == DeliveryTimeType.CEREMONY;
        LocalDateTime photoAt = at.minus(timeType == DeliveryTimeType.CEREMONY ? CEREMONY_PHOTO_LEAD : WEDDING_PHOTO_LEAD);
        // 온우림은 예약 발송을 배송 날짜의 시·분으로만 받는다 — 자정을 넘기면 그날 00:00
        if (!photoAt.toLocalDate().equals(at.toLocalDate())) {
            photoAt = at.toLocalDate().atStartOfDay();
        }
        long expected = items.stream().mapToLong(i -> i.getOnurimPrice() * i.getQuantity()).sum();
        boolean hasReceiverPhone = !isBlank(d.receiverPhone());
        return new OnurimOrderRequest(
            externalRef,
            order.getCompanyId(),
            items.get(0).getVendorCompanyId(),
            items.stream().map(i -> new OnurimOrderRequest.Item(i.getOnurimProductId(), i.getQuantity())).toList(),
            expected,
            RegionNames.fullSido(d.sido()),
            RegionNames.onurimSigungu(d.sido(), d.sigungu()),
            at.format(DATE),
            timeType.onurimLabel(),
            timeType.hasTime() ? at.format(HOUR) : "",
            timeType.hasTime() ? at.format(MINUTE) : "",
            timeType == DeliveryTimeType.CUSTOM ? order.getIntake().deliveryTimeCustom() : null,
            address,
            d.deliveryAddressDetail(),
            eventType,
            placeName,
            isBlank(d.ribbonLeft()) ? d.ordererName() : d.ribbonLeft(),
            d.ribbonRight(),
            d.ordererName(),
            formatPhone(d.ordererPhone()),
            d.receiverName(),
            hasReceiverPhone ? formatPhone(d.receiverPhone()) : "",
            true,
            hasReceiverPhone,
            scheduled ? "scheduled" : "immediate",
            scheduled ? photoAt.format(HOUR) : null,
            scheduled ? photoAt.format(MINUTE) : null,
            vendorMemo);
    }

    /** 01012345678 → 010-1234-5678 (온우림 발주 화면과 같은 표기). 유선 등 다른 길이는 그대로. */
    static String formatPhone(String digits) {
        if (digits == null) {
            return "";
        }
        if (digits.length() == 11) {
            return digits.substring(0, 3) + "-" + digits.substring(3, 7) + "-" + digits.substring(7);
        }
        if (digits.length() == 10) {
            return digits.substring(0, 3) + "-" + digits.substring(3, 6) + "-" + digits.substring(6);
        }
        return digits;
    }

    private static boolean isBlank(String v) {
        return v == null || v.isBlank();
    }
}
