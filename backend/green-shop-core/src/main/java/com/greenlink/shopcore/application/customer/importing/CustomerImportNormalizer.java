package com.greenlink.shopcore.application.customer.importing;

import com.greenlink.shopcore.domain.customer.model.CustomerExtras;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 엑셀 한 행을 정리·검증한다(#1220). 선택 칸이 형식에 맞지 않으면 그 칸만 버리고 경고로 남긴다 — 행 전체를 버리는 것은
 * 핸드폰·전화번호가 둘 다 없거나 형식이 틀린 경우뿐. 번호는 핸드폰 → 없으면 전화번호.
 */
public final class CustomerImportNormalizer {

    private static final Pattern PHONE = Pattern.compile("^0\\d{8,10}$");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern DATE_SEP = Pattern.compile("^(\\d{2,4})\\D+(\\d{1,2})\\D+(\\d{1,2})\\D*$");
    private static final Pattern DATE_8 = Pattern.compile("^(\\d{4})(\\d{2})(\\d{2})$");
    private static final Pattern DATE_6 = Pattern.compile("^(\\d{2})(\\d{2})(\\d{2})$");

    private final int currentYear;

    public CustomerImportNormalizer(int currentYear) {
        this.currentYear = currentYear;
    }

    public ImportRow normalize(RawImportRow raw) {
        List<String> warnings = new ArrayList<>();
        Map<ImportField, String> out = new EnumMap<>(ImportField.class);
        long points = 0;
        Integer orderCount = null;
        for (Map.Entry<ImportField, String> e : raw.values().entrySet()) {
            ImportField field = e.getKey();
            String v = blankToNull(e.getValue());
            if (v == null) {
                continue;
            }
            switch (field.kind()) {
                case PHONE -> {
                    String phone = phone(v);
                    if (phone == null) {
                        warnings.add(field.label() + " 형식이 맞지 않아 뺐어요");
                    } else {
                        out.put(field, phone);
                    }
                }
                case POSTAL -> {
                    String digits = v.replaceAll("\\D", "");
                    if (digits.length() == 5) {
                        out.put(field, digits);
                    } else {
                        warnings.add(field.label() + "(" + v + ")는 5자리가 아니라 뺐어요");
                    }
                }
                case EMAIL -> {
                    if (v.length() <= field.max() && EMAIL.matcher(v).matches()) {
                        out.put(field, v);
                    } else {
                        warnings.add("이메일 형식이 맞지 않아 뺐어요");
                    }
                }
                case BIZ_NO -> {
                    String digits = v.replaceAll("\\D", "");
                    if (digits.length() == 10) {
                        out.put(field, digits);
                    } else {
                        warnings.add("사업자번호가 10자리가 아니라 뺐어요");
                    }
                }
                case DATE -> {
                    LocalDate d = date(v);
                    if (d == null) {
                        warnings.add(field.label() + "(" + v + ")를 날짜로 읽지 못해 뺐어요");
                    } else {
                        out.put(field, d.toString());
                    }
                }
                case NUMBER -> {
                    Long n = number(v);
                    if (n == null || n < 0) {
                        warnings.add(field.label() + "(" + v + ")를 숫자로 읽지 못해 뺐어요");
                    } else if (field == ImportField.POINTS) {
                        points = n;
                    } else if (n > CustomerExtras.ORDER_COUNT_MAX) {
                        warnings.add(field.label() + "가 너무 커서 뺐어요");
                    } else {
                        orderCount = n.intValue();
                    }
                }
                case TEXT -> {
                    if (v.length() > field.max()) {
                        warnings.add(field.label() + "가 " + field.max() + "자를 넘어 뒤를 잘랐어요");
                        v = v.substring(0, field.max()).strip();
                    }
                    out.put(field, v);
                }
            }
        }
        LinkedHashSet<String> senders = new LinkedHashSet<>();
        for (String s : raw.senders()) {
            String v = blankToNull(s);
            if (v != null) {
                senders.add(v.length() > CustomerExtras.SENDER_MAX ? v.substring(0, CustomerExtras.SENDER_MAX).strip() : v);
            }
        }
        String phone = out.containsKey(ImportField.MOBILE) ? out.get(ImportField.MOBILE) : out.get(ImportField.TEL);
        String error = phone == null ? "핸드폰·전화번호가 없거나 형식이 맞지 않아요" : null;
        return new ImportRow(raw.rowNo(), phone, out, List.copyOf(senders), points, orderCount, warnings, error);
    }

    /** 숫자만 남기고, 엑셀 숫자 칸에서 앞의 0이 빠진 번호(1012345678)는 0을 붙인다 */
    static String phone(String raw) {
        String digits = raw.replaceAll("\\D", "");
        if (!digits.startsWith("0") && digits.length() >= 8 && digits.length() <= 10) {
            digits = "0" + digits;
        }
        return PHONE.matcher(digits).matches() ? digits : null;
    }

    LocalDate date(String raw) {
        String v = raw.strip();
        Matcher m = DATE_SEP.matcher(v);
        if (m.matches()) {
            return of(year(m.group(1)), m.group(2), m.group(3));
        }
        String digits = v.replaceAll("\\D", "");
        if (!digits.equals(v.replaceAll("\\s", ""))) {
            return null;
        }
        m = DATE_8.matcher(digits);
        if (m.matches()) {
            return of(Integer.parseInt(m.group(1)), m.group(2), m.group(3));
        }
        m = DATE_6.matcher(digits);
        if (m.matches()) {
            return of(year(m.group(1)), m.group(2), m.group(3));
        }
        return null;
    }

    /** 두 자리 연도: 올해 뒤 두 자리보다 크면 1900년대 */
    private int year(String y) {
        if (y.length() == 4) {
            return Integer.parseInt(y);
        }
        if (y.length() != 2) {
            return -1;
        }
        int yy = Integer.parseInt(y);
        return yy > currentYear % 100 ? 1900 + yy : 2000 + yy;
    }

    private static LocalDate of(int year, String month, String day) {
        if (year < 1900 || year > 2100) {
            return null;
        }
        try {
            return LocalDate.of(year, Integer.parseInt(month), Integer.parseInt(day));
        } catch (DateTimeException | NumberFormatException e) {
            return null;
        }
    }

    private static Long number(String raw) {
        String v = raw.replace(",", "").strip();
        if (v.endsWith(".0")) {
            v = v.substring(0, v.length() - 2);
        }
        try {
            return Long.parseLong(v);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String blankToNull(String v) {
        if (v == null) {
            return null;
        }
        String s = v.strip();
        return s.isEmpty() ? null : s;
    }
}
