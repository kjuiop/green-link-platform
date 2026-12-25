package com.greenlink.shop.adapter.in.web;

import com.greenlink.shopcore.application.deposit.dto.InvoiceView;
import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;
import com.greenlink.shopcore.domain.customer.model.CustomerProfile;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.format.DateTimeFormatter;

/**
 * 월말 청구서 엑셀(#1121). 화면과 같은 InvoiceView 를 그대로 옮긴다 — 금액 계산 없음.
 * 위: 공급자·공급받는 자 / 가운데: 주문별 상품 줄·조정 줄·주문 소계 / 아래: 합계·입금 계좌.
 */
@Component
public class InvoiceExcelWriter {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy.MM.dd");
    private static final String[] HEADER = {"주문번호", "일자", "장소·받는 분", "상품", "규격", "수량", "단가", "금액", "입금", "미수"};
    static final int TOTAL_SALE_COL = 7;
    static final int TOTAL_ALLOCATED_COL = 8;
    static final int TOTAL_OUTSTANDING_COL = 9;

    public byte[] write(InvoiceView v) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sh = wb.createSheet("청구서");
            CellStyle money = wb.createCellStyle();
            money.setDataFormat(wb.createDataFormat().getFormat("#,##0"));
            Font bold = wb.createFont();
            bold.setBold(true);
            CellStyle head = wb.createCellStyle();
            head.setFont(bold);
            head.setBorderBottom(BorderStyle.THIN);
            CellStyle boldMoney = wb.createCellStyle();
            boldMoney.cloneStyleFrom(money);
            boldMoney.setFont(bold);

            int r = 0;
            Row title = sh.createRow(r++);
            text(title, 0, "청구서(거래명세서) " + v.month().getYear() + "년 " + v.month().getMonthValue() + "월").setCellStyle(head);
            r++;
            BrandBusinessInfo s = v.supplier();
            CustomerProfile p = v.customer().profile();
            r = pair(sh, r, "공급자", nz(s.businessName(), v.brandName()), "공급받는 자",
                nz(p == null ? null : p.companyName(), v.customer().name()));
            r = pair(sh, r, "대표자", s.ownerName(), "담당자", p == null || p.contactName() == null ? v.customer().name() : p.contactName());
            r = pair(sh, r, "사업자번호", bizNo(s.bizNo()), "사업자번호", bizNo(p == null ? null : p.bizNo()));
            r = pair(sh, r, "주소", s.address(), "연락처", v.customer().phone());
            r = pair(sh, r, "전화", s.phone(), "이메일", p == null ? null : p.email());
            r = pair(sh, r, null, null, "사업장주소", p == null ? null : p.fullBizAddress());
            r = pair(sh, r, null, null, "업태·종목", p == null ? null : p.bizTypeAndItem());
            r++;

            Row h = sh.createRow(r++);
            for (int i = 0; i < HEADER.length; i++) {
                text(h, i, HEADER[i]).setCellStyle(head);
            }
            for (InvoiceView.Order o : v.orders()) {
                String place = join(o.placeName(), o.receiverName());
                boolean first = true;
                for (InvoiceView.Item it : o.items()) {
                    Row row = sh.createRow(r++);
                    if (first) {
                        text(row, 0, o.orderNo());
                        text(row, 1, o.bookedOn().format(DAY));
                        text(row, 2, place);
                        first = false;
                    }
                    text(row, 3, it.name());
                    text(row, 4, it.spec());
                    num(row, 5, it.quantity(), null);
                    num(row, 6, it.unitPrice(), money);
                    num(row, 7, it.lineAmount(), money);
                }
                if (o.adjustmentAmount() != 0) {
                    Row row = sh.createRow(r++);
                    text(row, 3, "조정" + (o.adjustmentReason() == null ? "" : " · " + o.adjustmentReason()));
                    num(row, 7, o.adjustmentAmount(), money);
                }
                Row sub = sh.createRow(r++);
                text(sub, 3, "주문 합계");
                num(sub, 7, o.sale(), boldMoney);
                num(sub, 8, o.allocated(), money);
                num(sub, 9, o.outstanding(), boldMoney);
            }
            r++;
            Row total = sh.createRow(r++);
            text(total, 3, "청구 합계").setCellStyle(head);
            num(total, TOTAL_SALE_COL, v.saleTotal(), boldMoney);
            num(total, TOTAL_ALLOCATED_COL, v.allocatedTotal(), boldMoney);
            num(total, TOTAL_OUTSTANDING_COL, v.outstandingTotal(), boldMoney);
            if (s.bankAccount() != null) {
                r++;
                text(sh.createRow(r), 0, "입금 계좌: " + join(join(s.bankName(), s.bankAccount()), s.accountHolder()));
            }
            int[] widths = {18, 11, 26, 24, 10, 6, 11, 12, 12, 12};
            for (int i = 0; i < widths.length; i++) {
                sh.setColumnWidth(i, widths[i] * 256);
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static int pair(Sheet sh, int r, String l1, String v1, String l2, String v2) {
        Row row = sh.createRow(r);
        text(row, 0, l1);
        text(row, 1, v1);
        text(row, 5, l2);
        text(row, 6, v2);
        return r + 1;
    }

    private static Cell text(Row row, int col, String value) {
        Cell c = row.createCell(col);
        if (value != null) {
            c.setCellValue(value);
        }
        return c;
    }

    private static void num(Row row, int col, long value, CellStyle style) {
        Cell c = row.createCell(col);
        c.setCellValue(value);
        if (style != null) {
            c.setCellStyle(style);
        }
    }

    private static String nz(String v, String fallback) {
        return v == null ? fallback : v;
    }

    private static String join(String a, String b) {
        if (a == null) {
            return b;
        }
        return b == null ? a : a + " · " + b;
    }

    static String bizNo(String d) {
        return d == null || d.length() != 10 ? d : d.substring(0, 3) + "-" + d.substring(3, 5) + "-" + d.substring(5);
    }
}
