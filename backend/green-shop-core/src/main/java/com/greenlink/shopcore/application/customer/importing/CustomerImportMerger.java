package com.greenlink.shopcore.application.customer.importing;

import com.greenlink.shopcore.domain.customer.model.CustomerExtras;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 파일 안에서 같은 번호 행을 하나로 합친다(#1220, 사용자 결정 "같은 번호는 하나로 통합").
 * <ul>
 *   <li>고객등록일자가 이른 행부터(없으면 맨 앞, 같으면 엑셀 위쪽부터) 차례로 합친다</li>
 *   <li>빈 칸은 채우고, 값이 다르면 뒤(더 최근) 행 값으로 덮어쓴다 — 덮어써서 사라진 값은 메모로 남긴다</li>
 *   <li>예전 고객번호·비고는 서로 다른 값을 모두 이어 붙이고, 적립포인트·거래건수는 더하고, 보내는 분은 합친다</li>
 * </ul>
 */
public final class CustomerImportMerger {

    private CustomerImportMerger() {}

    public static List<ImportCustomer> merge(List<ImportRow> rows) {
        Map<String, List<ImportRow>> byPhone = new LinkedHashMap<>();
        for (ImportRow r : rows) {
            if (r.phone() != null) {
                byPhone.computeIfAbsent(r.phone(), k -> new ArrayList<>()).add(r);
            }
        }
        List<ImportCustomer> out = new ArrayList<>(byPhone.size());
        byPhone.forEach((phone, group) -> out.add(mergeGroup(phone, group)));
        return out;
    }

    private static ImportCustomer mergeGroup(String phone, List<ImportRow> group) {
        List<ImportRow> ordered = new ArrayList<>(group);
        ordered.sort(Comparator
            .comparing((ImportRow r) -> r.values().get(ImportField.REGISTERED_ON),
                Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparingInt(ImportRow::rowNo));
        Map<ImportField, String> values = new EnumMap<>(ImportField.class);
        LinkedHashSet<String> legacyNos = new LinkedHashSet<>();
        LinkedHashSet<String> notes = new LinkedHashSet<>();
        LinkedHashSet<String> senders = new LinkedHashSet<>();
        List<FieldChange> changes = new ArrayList<>();
        List<String> otherValues = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        long points = 0;
        Integer orderCount = null;
        boolean first = true;
        for (ImportRow r : ordered) {
            for (Map.Entry<ImportField, String> e : r.values().entrySet()) {
                ImportField f = e.getKey();
                String v = e.getValue();
                if (f == ImportField.LEGACY_NO) {
                    legacyNos.add(v);
                } else if (f == ImportField.NOTE) {
                    notes.add(v);
                } else {
                    String before = values.get(f);
                    if (before == null) {
                        values.put(f, v);
                        if (!first) {
                            changes.add(new FieldChange(r.rowNo(), f.label(), null, v, FieldChange.Action.FILLED));
                        }
                    } else if (!before.equals(v)) {
                        values.put(f, v);
                        changes.add(new FieldChange(r.rowNo(), f.label(), before, v, FieldChange.Action.OVERWRITTEN));
                        otherValues.add(f.label() + ": " + before);
                    }
                }
            }
            senders.addAll(r.senders());
            points += r.points();
            if (r.orderCount() != null) {
                orderCount = (orderCount == null ? 0 : orderCount) + r.orderCount();
            }
            for (String w : r.warnings()) {
                warnings.add(r.rowNo() + "행: " + w);
            }
            first = false;
        }
        if (!legacyNos.isEmpty()) {
            String joined = String.join(", ", legacyNos);
            values.put(ImportField.LEGACY_NO, clip(joined, CustomerExtras.LEGACY_NO_MAX));
        }
        if (orderCount != null && orderCount > CustomerExtras.ORDER_COUNT_MAX) {
            orderCount = CustomerExtras.ORDER_COUNT_MAX;
        }
        List<String> senderList = new ArrayList<>(senders);
        if (senderList.size() > CustomerExtras.SENDER_LIMIT) {
            warnings.add("보내는 분이 " + CustomerExtras.SENDER_LIMIT + "개를 넘어 앞의 "
                + CustomerExtras.SENDER_LIMIT + "개만 남겼어요");
            senderList = senderList.subList(0, CustomerExtras.SENDER_LIMIT);
        }
        List<Integer> rowNos = group.stream().map(ImportRow::rowNo).sorted().toList();
        return new ImportCustomer(phone, rowNos, values, List.copyOf(senderList), points, orderCount,
            List.copyOf(notes), changes, otherValues, warnings);
    }

    static String clip(String v, int max) {
        return v.length() > max ? v.substring(0, max) : v;
    }
}
