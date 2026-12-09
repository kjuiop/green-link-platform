package com.greenlink.shopcore.domain.order.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * 비슷한 주문(중복 의심) 판정 규칙. 같은 발주사·같은 배송일 주문 중에서
 * 사람(받는 분 또는 주문자 전화)이 같고, 일치 항목이 3개 이상이면 의심한다.
 * 장례식장처럼 장소·상품·리본 문구만 같은 주문은 흔하므로 사람 일치 없이는 의심하지 않는다.
 * (주문접수 웹 명세 3.5 O30~O37)
 * <p>온우림 green-link-core {@code DuplicateOrderRule}(#1062)을 그대로 복사했다(#1083) — 기준을 바꿀 때는 두 곳을 함께 바꾼다.
 */
public final class DuplicateOrderRule {

    public static final int MIN_MATCHES = 3;

    public enum Field {
        RECIPIENT("받는 분"),
        ORDERER_PHONE("주문자 전화"),
        PLACE("장소"),
        PRODUCT("상품"),
        RIBBON("리본 문구");

        private final String label;

        Field(String label) { this.label = label; }

        public String label() { return label; }
    }

    /** 비교할 주문 내용. 상품은 ID 또는 이름 중 하나라도 겹치면 같은 상품으로 본다. */
    public record Subject(String ordererPhone, String recipientName, String recipientPhone, String placeName,
                          String address, Collection<Long> productIds, Collection<String> productNames,
                          String ribbonRight) {
    }

    private DuplicateOrderRule() {}

    /** 일치한 항목. 의심 대상이 아니면 빈 목록. */
    public static List<Field> match(Subject input, Subject existing) {
        Set<Field> matched = EnumSet.noneOf(Field.class);
        if (sameText(input.recipientName(), existing.recipientName())
                || samePhone(input.recipientPhone(), existing.recipientPhone())) {
            matched.add(Field.RECIPIENT);
        }
        if (samePhone(input.ordererPhone(), existing.ordererPhone())) {
            matched.add(Field.ORDERER_PHONE);
        }
        if (sameText(input.placeName(), existing.placeName()) || sameText(input.address(), existing.address())) {
            matched.add(Field.PLACE);
        }
        if (overlaps(input.productIds(), existing.productIds()) || overlapsText(input.productNames(), existing.productNames())) {
            matched.add(Field.PRODUCT);
        }
        if (sameText(input.ribbonRight(), existing.ribbonRight())) {
            matched.add(Field.RIBBON);
        }
        boolean samePerson = matched.contains(Field.RECIPIENT) || matched.contains(Field.ORDERER_PHONE);
        return samePerson && matched.size() >= MIN_MATCHES ? new ArrayList<>(matched) : List.of();
    }

    static String normalizeText(String s) {
        return s == null ? "" : s.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    static String normalizePhone(String s) {
        return s == null ? "" : s.replaceAll("\\D", "");
    }

    private static boolean sameText(String a, String b) {
        String na = normalizeText(a);
        return !na.isEmpty() && na.equals(normalizeText(b));
    }

    private static boolean samePhone(String a, String b) {
        String na = normalizePhone(a);
        return na.length() >= 9 && na.equals(normalizePhone(b));
    }

    private static boolean overlaps(Collection<Long> a, Collection<Long> b) {
        if (a == null || b == null) return false;
        return a.stream().filter(Objects::nonNull).anyMatch(b::contains);
    }

    private static boolean overlapsText(Collection<String> a, Collection<String> b) {
        if (a == null || b == null) return false;
        Set<String> nb = new java.util.HashSet<>();
        b.forEach(x -> { String n = normalizeText(x); if (!n.isEmpty()) nb.add(n); });
        return a.stream().map(DuplicateOrderRule::normalizeText).anyMatch(nb::contains);
    }
}
