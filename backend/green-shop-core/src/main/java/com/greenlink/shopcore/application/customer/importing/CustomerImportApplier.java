package com.greenlink.shopcore.application.customer.importing;

import com.greenlink.shopcore.domain.customer.model.CustomerExtras;
import com.greenlink.shopcore.domain.customer.model.CustomerProfile;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 합친 고객을 저장할 값으로 바꾼다(#1220).
 * 새 고객: 엑셀 값 그대로. 이미 등록된 고객: 등록된 값은 지키고 빈 칸만 엑셀로 채운다 — 다른 엑셀 값은 메모로 남긴다.
 * 예전 고객번호는 이어 붙이고, 보내는 분은 합친다.
 */
public final class CustomerImportApplier {

    static final String MEMO_HEADER = "[엑셀 이관]";
    static final String NO_NAME = "이름 없음";
    private static final int NAME_MAX = 50;

    private CustomerImportApplier() {}

    /** 저장할 거래처 정보·추가 정보·메모 블록과, 기존 고객과 비교한 칸 변화 */
    public record Result(CustomerProfile profile, CustomerExtras extras, String memoBlock, List<FieldChange> changes) {}

    /** 새 고객 이름: 대표자명 → 거래처명 → "이름 없음" */
    public static String nameFor(ImportCustomer c) {
        String v = c.values().get(ImportField.CEO_NAME);
        if (v == null) {
            v = c.values().get(ImportField.COMPANY_NAME);
        }
        if (v == null) {
            return NO_NAME;
        }
        return v.length() > NAME_MAX ? v.substring(0, NAME_MAX).strip() : v;
    }

    /** 고객구분 매핑이 없으면 사업자번호가 있으면 기업, 없으면 개인 */
    public static ShopCustomerSegment segmentFor(ImportCustomer c, Map<String, ShopCustomerSegment> segmentMap) {
        String raw = c.rawSegment();
        ShopCustomerSegment mapped = raw == null || segmentMap == null ? null : segmentMap.get(raw);
        if (mapped != null && mapped.selectable()) {
            return mapped;
        }
        return c.values().containsKey(ImportField.BIZ_NO) ? ShopCustomerSegment.BUSINESS : ShopCustomerSegment.PERSONAL;
    }

    public static Result forNew(ImportCustomer c, ShopCustomerSegment segment) {
        Map<ImportField, String> values = storedOnly(c.values());
        CustomerProfile profile = profile(values, CustomerProfile.EMPTY, segment);
        CustomerExtras extras = extras(values, c.senders(), c.orderCount());
        return new Result(profile, extras, memoBlock(c, List.of()), List.of());
    }

    public static Result forExisting(ImportCustomer c, ShopCustomer existing, CustomerExtras existingExtras) {
        CustomerProfile base = existing.getProfile();
        Map<ImportField, String> current = valuesOf(base, existingExtras);
        Map<ImportField, String> next = new EnumMap<>(current);
        List<FieldChange> changes = new ArrayList<>();
        List<String> kept = new ArrayList<>();
        for (Map.Entry<ImportField, String> e : storedOnly(c.values()).entrySet()) {
            ImportField f = e.getKey();
            String incoming = e.getValue();
            String have = current.get(f);
            if (have == null) {
                next.put(f, incoming);
                changes.add(new FieldChange(null, f.label(), null, incoming, FieldChange.Action.FILLED));
            } else if (f == ImportField.LEGACY_NO) {
                String joined = joinDistinct(have, incoming);
                if (!joined.equals(have)) {
                    next.put(f, CustomerImportMerger.clip(joined, CustomerExtras.LEGACY_NO_MAX));
                    changes.add(new FieldChange(null, f.label(), have, next.get(f), FieldChange.Action.FILLED));
                }
            } else if (!have.equals(incoming)) {
                changes.add(new FieldChange(null, f.label(), have, incoming, FieldChange.Action.KEPT));
                kept.add(f.label() + ": " + incoming);
            }
        }
        Integer orderCount = existingExtras.legacyOrderCount();
        if (orderCount == null && c.orderCount() != null) {
            orderCount = c.orderCount();
            changes.add(new FieldChange(null, ImportField.ORDER_COUNT.label(), null, String.valueOf(orderCount),
                FieldChange.Action.FILLED));
        }
        LinkedHashSet<String> senders = new LinkedHashSet<>(existingExtras.senderNames());
        int before = senders.size();
        for (String s : c.senders()) {
            if (senders.size() >= CustomerExtras.SENDER_LIMIT) {
                break;
            }
            senders.add(s);
        }
        if (senders.size() > before) {
            changes.add(new FieldChange(null, "보내는 분", null, (senders.size() - before) + "명 추가",
                FieldChange.Action.FILLED));
        }
        CustomerProfile profile = profile(next, base, base.segment());
        CustomerExtras extras = extras(next, new ArrayList<>(senders), orderCount);
        return new Result(profile, extras, memoBlock(c, kept), changes);
    }

    /** 메모에 붙일 블록. 비고·덮어써서 사라진 값·지키고 남긴 엑셀 값이 없으면 null */
    static String memoBlock(ImportCustomer c, List<String> kept) {
        List<String> lines = new ArrayList<>(c.notes());
        List<String> others = new ArrayList<>(c.otherValues());
        others.addAll(kept);
        if (!others.isEmpty()) {
            lines.add("다른 값 — " + String.join(" · ", others));
        }
        if (lines.isEmpty()) {
            return null;
        }
        return MEMO_HEADER + "\n" + String.join("\n", lines);
    }

    /** 지금 메모 뒤에 블록을 붙인다(이미 들어 있으면 그대로 — 다시 가져와도 두 번 붙지 않게). 최대 길이에서 자른다 */
    public static String appendMemo(String memo, String block) {
        if (block == null || (memo != null && memo.contains(block))) {
            return memo;
        }
        String merged = memo == null || memo.isBlank() ? block : memo + "\n\n" + block;
        return merged.length() > ShopCustomer.MEMO_MAX ? merged.substring(0, ShopCustomer.MEMO_MAX) : merged;
    }

    private static Map<ImportField, String> storedOnly(Map<ImportField, String> values) {
        Map<ImportField, String> out = new EnumMap<>(ImportField.class);
        values.forEach((k, v) -> {
            if (k.stored() && k != ImportField.ORDER_COUNT) {
                out.put(k, v);
            }
        });
        return out;
    }

    static Map<ImportField, String> valuesOf(CustomerProfile p, CustomerExtras x) {
        Map<ImportField, String> m = new EnumMap<>(ImportField.class);
        put(m, ImportField.COMPANY_NAME, p.companyName());
        put(m, ImportField.BIZ_NO, p.bizNo());
        put(m, ImportField.EMAIL, p.email());
        put(m, ImportField.BIZ_POSTAL, p.postalCode());
        put(m, ImportField.BIZ_ADDRESS, p.bizAddress());
        put(m, ImportField.BIZ_TYPE, p.bizType());
        put(m, ImportField.BIZ_ITEM, p.bizItem());
        put(m, ImportField.LEGACY_NO, x.legacyNo());
        put(m, ImportField.GROUP_CODE, x.groupCode());
        put(m, ImportField.CEO_NAME, x.ceoName());
        put(m, ImportField.DEPARTMENT, x.department());
        put(m, ImportField.JOB_TITLE, x.jobTitle());
        put(m, ImportField.TEL, x.tel());
        put(m, ImportField.WORK_POSTAL, x.workPostalCode());
        put(m, ImportField.WORK_ADDRESS, x.workAddress());
        put(m, ImportField.HOME_POSTAL, x.homePostalCode());
        put(m, ImportField.HOME_ADDRESS, x.homeAddress());
        put(m, ImportField.ORDERER, x.orderer());
        put(m, ImportField.BIRTH_DATE, x.birthDate() == null ? null : x.birthDate().toString());
        put(m, ImportField.ANNIVERSARY, x.anniversary() == null ? null : x.anniversary().toString());
        put(m, ImportField.BIZ_NAME, x.bizName());
        put(m, ImportField.REGISTERED_ON, x.legacyRegisteredOn() == null ? null : x.legacyRegisteredOn().toString());
        return m;
    }

    private static CustomerProfile profile(Map<ImportField, String> v, CustomerProfile base, ShopCustomerSegment seg) {
        return new CustomerProfile(seg, v.get(ImportField.COMPANY_NAME), base.contactName(), v.get(ImportField.BIZ_NO),
            v.get(ImportField.EMAIL), base.paymentTerms(), v.get(ImportField.BIZ_POSTAL), v.get(ImportField.BIZ_ADDRESS),
            base.bizAddressDetail(), v.get(ImportField.BIZ_TYPE), v.get(ImportField.BIZ_ITEM), base.cashReceiptType(),
            base.cashReceiptNumber());
    }

    private static CustomerExtras extras(Map<ImportField, String> v, List<String> senders, Integer orderCount) {
        return new CustomerExtras(v.get(ImportField.LEGACY_NO), v.get(ImportField.GROUP_CODE),
            v.get(ImportField.CEO_NAME), v.get(ImportField.DEPARTMENT), v.get(ImportField.JOB_TITLE),
            v.get(ImportField.TEL), v.get(ImportField.WORK_POSTAL), v.get(ImportField.WORK_ADDRESS),
            v.get(ImportField.HOME_POSTAL), v.get(ImportField.HOME_ADDRESS), v.get(ImportField.ORDERER),
            date(v.get(ImportField.BIRTH_DATE)), date(v.get(ImportField.ANNIVERSARY)), v.get(ImportField.BIZ_NAME),
            date(v.get(ImportField.REGISTERED_ON)), orderCount, senders);
    }

    private static String joinDistinct(String have, String incoming) {
        LinkedHashSet<String> parts = new LinkedHashSet<>(List.of(have.split(",\\s*")));
        parts.addAll(List.of(incoming.split(",\\s*")));
        return String.join(", ", parts);
    }

    private static LocalDate date(String v) {
        return v == null ? null : LocalDate.parse(v);
    }

    private static void put(Map<ImportField, String> m, ImportField f, String v) {
        if (v != null) {
            m.put(f, v);
        }
    }
}
