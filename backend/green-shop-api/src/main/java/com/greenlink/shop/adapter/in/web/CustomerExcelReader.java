package com.greenlink.shop.adapter.in.web;

import com.greenlink.shopcore.application.customer.importing.ImportField;
import com.greenlink.shopcore.application.customer.importing.RawImportRow;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 고객 엑셀(.xlsx·.xls) 첫 시트를 읽는다(#1220). 머리글 이름으로 칸을 찾으므로 칸 순서가 달라도 된다.
 * {@link ImportField} 에 맞는 머리글만 읽고, 나머지 칸(신용카드·DC카드·계좌번호 등)은 값을 읽지 않는다.
 * 머리글이 그냥 "우편번호" 면 바로 앞의 주소 칸(직장·홈·사업자)의 우편번호로 본다.
 * "발주자"·"발주자1"·"발주자2"… 칸은 모두 읽어 ", " 로 이어 발주자 한 칸에 담는다(#1222).
 */
@Component
public class CustomerExcelReader {

    static final int HEADER_SCAN_ROWS = 10;
    static final int MAX_ROWS = 20_000;
    private static final Pattern SENDER = Pattern.compile("^(?:보내는분|보내는사람|보내는이)(\\d{1,2})$");
    private static final Pattern ORDERER = Pattern.compile("^(?:발주자|발주인)\\d{0,2}$");
    private static final Map<String, ImportField> ALIASES = new HashMap<>();

    static {
        alias(ImportField.LEGACY_NO, "고객번호", "고객코드");
        alias(ImportField.SEGMENT, "고객구분", "구분");
        alias(ImportField.GROUP_CODE, "그룹코드", "그룹");
        alias(ImportField.COMPANY_NAME, "거래처명", "거래처", "상호");
        alias(ImportField.CEO_NAME, "대표자명", "대표자", "고객명", "성명", "이름");
        alias(ImportField.DEPARTMENT, "부서", "부서명");
        alias(ImportField.JOB_TITLE, "직급", "직위", "직책");
        alias(ImportField.TEL, "전화번호", "전화", "일반전화");
        alias(ImportField.MOBILE, "핸드폰", "핸드폰번호", "휴대폰", "휴대폰번호", "휴대전화");
        alias(ImportField.WORK_ADDRESS, "직장주소", "회사주소");
        alias(ImportField.WORK_POSTAL, "직장우편번호", "회사우편번호");
        alias(ImportField.HOME_ADDRESS, "홈주소", "집주소", "자택주소");
        alias(ImportField.HOME_POSTAL, "홈우편번호", "집우편번호", "자택우편번호");
        alias(ImportField.EMAIL, "이메일", "email", "e-mail", "메일");
        alias(ImportField.BIRTH_DATE, "생년월일", "생일");
        alias(ImportField.ANNIVERSARY, "결혼기념일", "기념일");
        alias(ImportField.BIZ_NO, "사업자번호", "사업자등록번호");
        alias(ImportField.BIZ_NAME, "사업처명", "사업자명", "사업자상호");
        alias(ImportField.BIZ_ADDRESS, "사업자주소", "사업장주소");
        alias(ImportField.BIZ_POSTAL, "사업자우편번호", "사업장우편번호");
        alias(ImportField.BIZ_TYPE, "업태");
        alias(ImportField.BIZ_ITEM, "종목");
        alias(ImportField.REGISTERED_ON, "고객등록일자", "등록일자", "등록일");
        alias(ImportField.POINTS, "적립포인트", "포인트", "적립금");
        alias(ImportField.ORDER_COUNT, "거래건수", "주문건수");
        alias(ImportField.NOTE, "비고", "메모");
    }

    private static void alias(ImportField field, String... names) {
        for (String n : names) {
            ALIASES.put(key(n), field);
        }
    }

    /** 머리글 비교용: 공백·괄호·점·밑줄·가운뎃점 제거, 소문자 */
    static String key(String header) {
        return header == null ? "" : header.replaceAll("[\\s()\\[\\]._·\\-]", "").toLowerCase();
    }

    public List<RawImportRow> read(InputStream in) {
        try (Workbook wb = WorkbookFactory.create(in)) {
            if (wb.getNumberOfSheets() == 0) {
                throw invalid();
            }
            Sheet sheet = wb.getSheetAt(0);
            if (sheet.getLastRowNum() > MAX_ROWS + HEADER_SCAN_ROWS) {
                throw new ShopBusinessException(ShopErrorCode.CUSTOMER_IMPORT_TOO_MANY);
            }
            DataFormatter formatter = new DataFormatter();
            FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            Header header = findHeader(sheet, formatter, evaluator);
            List<RawImportRow> rows = new ArrayList<>();
            for (int r = header.rowIndex + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                Map<ImportField, String> values = new EnumMap<>(ImportField.class);
                header.fields.forEach((col, field) -> {
                    String v = text(row.getCell(col), formatter, evaluator);
                    if (!v.isEmpty()) {
                        values.put(field, v);
                    }
                });
                String orderer = joinOrderers(row, header.orderers, formatter, evaluator);
                if (!orderer.isEmpty()) {
                    values.put(ImportField.ORDERER, orderer);
                }
                List<String> senders = new ArrayList<>();
                header.senders.values().forEach(col -> {
                    String v = text(row.getCell(col), formatter, evaluator);
                    if (!v.isEmpty()) {
                        senders.add(v);
                    }
                });
                if (!values.isEmpty() || !senders.isEmpty()) {
                    rows.add(new RawImportRow(r + 1, values, senders));
                }
            }
            if (rows.size() > MAX_ROWS) {
                throw new ShopBusinessException(ShopErrorCode.CUSTOMER_IMPORT_TOO_MANY);
            }
            return rows;
        } catch (IOException | RuntimeException e) {
            if (e instanceof ShopBusinessException sbe) {
                throw sbe;
            }
            throw invalid();
        }
    }

    private record Header(int rowIndex, Map<Integer, ImportField> fields, TreeMap<Integer, Integer> senders,
                          List<Integer> orderers) {}

    /** 발주자 칸들의 값을 겹치지 않게 ", " 로 잇고, 발주자 최대 길이에서 자른다 */
    private static String joinOrderers(Row row, List<Integer> cols, DataFormatter formatter, FormulaEvaluator evaluator) {
        LinkedHashSet<String> names = new LinkedHashSet<>();
        for (int col : cols) {
            String v = text(row.getCell(col), formatter, evaluator);
            if (!v.isEmpty()) {
                names.add(v);
            }
        }
        String joined = String.join(", ", names);
        int max = ImportField.ORDERER.max();
        return joined.length() > max ? joined.substring(0, max).strip() : joined;
    }

    /** 앞 10행 중 알아본 머리글이 가장 많은 행(핸드폰·전화번호 중 하나는 있어야 한다) */
    private static Header findHeader(Sheet sheet, DataFormatter formatter, FormulaEvaluator evaluator) {
        Header best = null;
        int bestScore = 0;
        for (int r = sheet.getFirstRowNum(); r <= Math.min(sheet.getLastRowNum(), HEADER_SCAN_ROWS); r++) {
            Row row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            Header h = parseHeader(r, row, formatter, evaluator);
            int score = h.fields.size() + h.senders.size() + (h.orderers.isEmpty() ? 0 : 1);
            boolean hasPhone = h.fields.containsValue(ImportField.MOBILE) || h.fields.containsValue(ImportField.TEL);
            if (hasPhone && score > bestScore) {
                best = h;
                bestScore = score;
            }
        }
        if (best == null) {
            throw invalid();
        }
        return best;
    }

    private static Header parseHeader(int rowIndex, Row row, DataFormatter formatter, FormulaEvaluator evaluator) {
        Map<Integer, ImportField> fields = new TreeMap<>();
        TreeMap<Integer, Integer> senders = new TreeMap<>();
        List<Integer> orderers = new ArrayList<>();
        ImportField lastAddress = null;
        for (Cell cell : row) {
            String k = key(text(cell, formatter, evaluator));
            if (k.isEmpty()) {
                continue;
            }
            int col = cell.getColumnIndex();
            Matcher m = SENDER.matcher(k);
            if (m.matches()) {
                senders.put(Integer.parseInt(m.group(1)), col);
                continue;
            }
            if (ORDERER.matcher(k).matches()) {
                orderers.add(col);
                continue;
            }
            if (k.equals("우편번호")) {
                ImportField postal = postalOf(lastAddress);
                if (postal != null && !fields.containsValue(postal)) {
                    fields.put(col, postal);
                }
                continue;
            }
            ImportField f = ALIASES.get(k);
            if (f == null || fields.containsValue(f)) {
                continue;
            }
            fields.put(col, f);
            if (f == ImportField.WORK_ADDRESS || f == ImportField.HOME_ADDRESS || f == ImportField.BIZ_ADDRESS) {
                lastAddress = f;
            }
        }
        return new Header(rowIndex, fields, senders, orderers);
    }

    private static ImportField postalOf(ImportField address) {
        if (address == null) {
            return null;
        }
        return switch (address) {
            case WORK_ADDRESS -> ImportField.WORK_POSTAL;
            case HOME_ADDRESS -> ImportField.HOME_POSTAL;
            case BIZ_ADDRESS -> ImportField.BIZ_POSTAL;
            default -> null;
        };
    }

    /** 날짜 서식 칸은 yyyy-MM-dd, 나머지는 엑셀에 보이는 그대로 */
    static String text(Cell cell, DataFormatter formatter, FormulaEvaluator evaluator) {
        if (cell == null) {
            return "";
        }
        try {
            CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
            if (type == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
                return cell.getLocalDateTimeCellValue().toLocalDate().toString();
            }
            return formatter.formatCellValue(cell, evaluator).strip();
        } catch (RuntimeException e) {
            return "";
        }
    }

    private static ShopBusinessException invalid() {
        return new ShopBusinessException(ShopErrorCode.CUSTOMER_IMPORT_FILE_INVALID);
    }
}
