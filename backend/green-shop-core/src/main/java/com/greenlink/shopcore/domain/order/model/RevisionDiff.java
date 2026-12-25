package com.greenlink.shopcore.domain.order.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 주문 수정 때 바뀐 항목(#1093, 이력용). 짧은 값은 "전→후", 긴 값(리본·카드·메모·주소·상품)은 항목명만.
 * 연락처는 뒤 4자리만 남긴다(감사 로그에 전체 번호를 쌓지 않는다).
 */
final class RevisionDiff {

    private static final DateTimeFormatter AT = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    private RevisionDiff() {}

    static List<String> of(ShopOrder before, ShopOrderDetails d, List<ShopOrderItem> items, ShopOrderIntake in, long total) {
        ShopOrderDetails b = before.getDetails();
        ShopOrderIntake bi = before.getIntake();
        List<String> out = new ArrayList<>();
        shortly(out, "접수 경로", bi.channel(), in.channel());
        shortly(out, "행사", b.eventKind(), d.eventKind());
        shortly(out, "주문자", b.ordererName(), d.ordererName());
        phone(out, "주문자 연락처", b.ordererPhone(), d.ordererPhone());
        if (!Objects.equals(b.deliveryAt(), d.deliveryAt())) {
            out.add("배송일 " + at(b.deliveryAt()) + "→" + at(d.deliveryAt()));
        }
        shortly(out, "배송시간", bi.timeType().onurimLabel(), in.timeType().onurimLabel());
        named(out, "배송시간 문구", bi.deliveryTimeCustom(), in.deliveryTimeCustom());
        // 예식·행사의 행사 시각은 배송 시각에서 나오므로 따로 적지 않는다
        if (!in.timeType().isEventStart() && !Objects.equals(bi.eventAt(), in.eventAt())) {
            out.add("예식 시각");
        }
        shortly(out, "장소", b.placeName(), d.placeName());
        named(out, "주소", b.deliveryAddress(), d.deliveryAddress());
        named(out, "상세 주소", b.deliveryAddressDetail(), d.deliveryAddressDetail());
        shortly(out, "지역", region(b), region(d));
        shortly(out, "받는 분", b.receiverName(), d.receiverName());
        phone(out, "받는 분 연락처", b.receiverPhone(), d.receiverPhone());
        named(out, "리본 왼쪽", b.ribbonLeft(), d.ribbonLeft());
        named(out, "리본 오른쪽", b.ribbonRight(), d.ribbonRight());
        named(out, "카드 문구", bi.cardMessage(), in.cardMessage());
        named(out, "요청 사항", b.memo(), d.memo());
        named(out, "수주사 메모", bi.vendorMemo(), in.vendorMemo());
        named(out, "내부 메모", bi.internalMemo(), in.internalMemo());
        shortly(out, "결제 조건", bi.paymentTerms(), in.paymentTerms());
        shortly(out, "현금영수증", bi.cashReceiptType(), in.cashReceiptType());
        named(out, "현금영수증 번호", bi.cashReceiptNumber(), in.cashReceiptNumber());
        if (!sameItems(before.getItems(), items)) {
            out.add("상품");
        }
        if (bi.adjustmentAmount() != in.adjustmentAmount() || !Objects.equals(bi.adjustmentReason(), in.adjustmentReason())) {
            out.add("조정");
        }
        if (before.getTotalAmount() != total) {
            out.add(String.format("합계 %,d원→%,d원", before.getTotalAmount(), total));
        }
        return out;
    }

    private static void shortly(List<String> out, String label, Object before, Object after) {
        if (!Objects.equals(before, after)) {
            out.add(label + " " + (before == null ? "없음" : before) + "→" + (after == null ? "없음" : after));
        }
    }

    private static void named(List<String> out, String label, String before, String after) {
        if (!Objects.equals(before, after)) {
            out.add(label);
        }
    }

    private static void phone(List<String> out, String label, String before, String after) {
        if (!Objects.equals(before, after)) {
            out.add(label + " " + tail(before) + "→" + tail(after));
        }
    }

    private static String tail(String phone) {
        return phone == null || phone.isEmpty() ? "없음" : "…" + phone.substring(Math.max(0, phone.length() - 4));
    }

    private static String region(ShopOrderDetails d) {
        return d.sido() == null && d.sigungu() == null ? null
            : ((d.sido() == null ? "" : d.sido()) + " " + (d.sigungu() == null ? "" : d.sigungu())).strip();
    }

    private static String at(LocalDateTime t) {
        return t == null ? "없음" : t.format(AT);
    }

    /** 순서·상품(판매 설정·자체 상품)·이름·규격·수량·단가가 모두 같으면 같은 상품 줄 */
    private static boolean sameItems(List<ShopOrderItem> a, List<ShopOrderItem> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            ShopOrderItem x = a.get(i);
            ShopOrderItem y = b.get(i);
            if (!Objects.equals(x.getSaleSettingId(), y.getSaleSettingId())
                || !Objects.equals(x.getOwnProductId(), y.getOwnProductId()) || !Objects.equals(x.getName(), y.getName())
                || !Objects.equals(x.getSpec(), y.getSpec()) || x.getQuantity() != y.getQuantity()
                || x.getUnitPrice() != y.getUnitPrice()) {
                return false;
            }
        }
        return true;
    }
}
