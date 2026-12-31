package com.greenlink.shopcore.domain.customer.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 고객 추가 정보(#1220). 예전 프로그램(엑셀)에서 옮겨 온 항목과 나중에 홈페이지와 연동할 항목.
 * 거래처 정보({@link CustomerProfile})와 따로 저장한다. 빈 값은 null, 보내는 분은 앞뒤 공백 정리·중복 제거한 목록.
 */
@SuppressWarnings("java:S107")
public record CustomerExtras(String legacyNo, String groupCode, String ceoName, String department, String jobTitle,
                             String tel, String workPostalCode, String workAddress, String homePostalCode,
                             String homeAddress, String orderer, LocalDate birthDate, LocalDate anniversary,
                             String bizName, LocalDate legacyRegisteredOn, Integer legacyOrderCount,
                             List<String> senderNames) {

    public static final int LEGACY_NO_MAX = 100;
    public static final int CODE_MAX = 30;
    public static final int NAME_MAX = 50;
    public static final int TEL_MAX = 20;
    public static final int ADDRESS_MAX = 200;
    public static final int BIZ_NAME_MAX = 100;
    public static final int SENDER_MAX = 100;
    public static final int SENDER_LIMIT = 30;
    public static final int ORDER_COUNT_MAX = 1_000_000;
    private static final Pattern POSTAL = Pattern.compile("^\\d{5}$");
    private static final Pattern TEL = Pattern.compile("^0\\d{8,10}$");

    public static final CustomerExtras EMPTY = new CustomerExtras(null, null, null, null, null, null, null, null, null,
        null, null, null, null, null, null, null, List.of());

    public CustomerExtras {
        senderNames = senderNames == null ? List.of() : List.copyOf(senderNames);
    }

    /** 직원 입력 검증: 공백 정리, 길이·형식이 맞지 않으면 SHOP_CUSTOMER_009 */
    public CustomerExtras normalize() {
        String tel1 = digitsOrNull(tel);
        if (tel1 != null && !TEL.matcher(tel1).matches()) {
            throw invalid();
        }
        String workPostal = postal(workPostalCode);
        String homePostal = postal(homePostalCode);
        if (legacyOrderCount != null && (legacyOrderCount < 0 || legacyOrderCount > ORDER_COUNT_MAX)) {
            throw invalid();
        }
        LinkedHashSet<String> senders = new LinkedHashSet<>();
        for (String s : senderNames) {
            String v = text(s, SENDER_MAX);
            if (v != null) {
                senders.add(v);
            }
        }
        if (senders.size() > SENDER_LIMIT) {
            throw invalid();
        }
        return new CustomerExtras(text(legacyNo, LEGACY_NO_MAX), text(groupCode, CODE_MAX), text(ceoName, NAME_MAX),
            text(department, NAME_MAX), text(jobTitle, NAME_MAX), tel1, workPostal, text(workAddress, ADDRESS_MAX),
            homePostal, text(homeAddress, ADDRESS_MAX), text(orderer, NAME_MAX), birthDate, anniversary,
            text(bizName, BIZ_NAME_MAX), legacyRegisteredOn, legacyOrderCount, new ArrayList<>(senders));
    }

    /** 바뀐 항목 이름(감사 로그용 — 값은 남기지 않는다) */
    public List<String> changedLabels(CustomerExtras next) {
        List<String> out = new ArrayList<>();
        if (!Objects.equals(legacyNo, next.legacyNo)) out.add("예전 고객번호");
        if (!Objects.equals(groupCode, next.groupCode)) out.add("그룹코드");
        if (!Objects.equals(ceoName, next.ceoName)) out.add("대표자명");
        if (!Objects.equals(department, next.department)) out.add("부서");
        if (!Objects.equals(jobTitle, next.jobTitle)) out.add("직급");
        if (!Objects.equals(tel, next.tel)) out.add("전화번호");
        if (!Objects.equals(workPostalCode, next.workPostalCode) || !Objects.equals(workAddress, next.workAddress)) {
            out.add("직장주소");
        }
        if (!Objects.equals(homePostalCode, next.homePostalCode) || !Objects.equals(homeAddress, next.homeAddress)) {
            out.add("홈주소");
        }
        if (!Objects.equals(orderer, next.orderer)) out.add("발주자");
        if (!Objects.equals(birthDate, next.birthDate)) out.add("생년월일");
        if (!Objects.equals(anniversary, next.anniversary)) out.add("결혼기념일");
        if (!Objects.equals(bizName, next.bizName)) out.add("사업처명");
        if (!Objects.equals(legacyRegisteredOn, next.legacyRegisteredOn)) out.add("예전 등록일자");
        if (!Objects.equals(legacyOrderCount, next.legacyOrderCount)) out.add("예전 거래건수");
        if (!senderNames.equals(next.senderNames)) out.add("보내는 분");
        return out;
    }

    private static String postal(String raw) {
        String v = digitsOrNull(raw);
        if (v != null && !POSTAL.matcher(v).matches()) {
            throw invalid();
        }
        return v;
    }

    private static String text(String raw, int max) {
        if (raw == null) {
            return null;
        }
        String v = raw.strip();
        if (v.length() > max) {
            throw invalid();
        }
        return v.isEmpty() ? null : v;
    }

    private static String digitsOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.replaceAll("[\\s-]", "");
    }

    private static ShopBusinessException invalid() {
        return new ShopBusinessException(ShopErrorCode.CUSTOMER_EXTRAS_INVALID);
    }
}
