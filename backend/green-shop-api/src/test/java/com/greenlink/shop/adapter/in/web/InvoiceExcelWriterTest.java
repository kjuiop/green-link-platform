package com.greenlink.shop.adapter.in.web;

import com.greenlink.shopcore.application.deposit.dto.InvoiceView;
import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;
import com.greenlink.shopcore.domain.customer.model.CustomerProfile;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InvoiceExcelWriterTest {

    @Test
    void 합계_줄은_청구서_합계와_같고_상품_조정_줄이_들어간다() throws Exception {
        var o1 = new InvoiceView.Order(5L, "S-5", LocalDate.of(2026, 12, 5), null, "장례식장", "김상주",
            List.of(new InvoiceView.Item("근조화환", "3단", 1, 100000, 100000)), 0, null, 100000, 100000, 0);
        var o2 = new InvoiceView.Order(6L, "S-6", LocalDate.of(2026, 12, 8), null, null, "박상주",
            List.of(new InvoiceView.Item("꽃바구니", null, 2, 22500, 45000)), 5000, "배송비", 50000, 20000, 30000);
        var v = new InvoiceView(YearMonth.of(2026, 12), "샵",
            BrandBusinessInfo.of(1L, "꽃집", "김대표", "1234567890", null, null, "국민", "123-456", "김대표", null),
            new InvoiceView.Customer(3L, "한빛", "01012345678", CustomerProfile.EMPTY), List.of(o1, o2), 150000, 120000, 30000);

        try (var wb = new XSSFWorkbook(new ByteArrayInputStream(new InvoiceExcelWriter().write(v)))) {
            Sheet sh = wb.getSheetAt(0);
            Row total = null;
            boolean adjustment = false;
            boolean bizNo = false;
            for (Row r : sh) {
                for (var c : r) {
                    String t = c.getCellType() == org.apache.poi.ss.usermodel.CellType.STRING ? c.getStringCellValue() : "";
                    if (t.equals("청구 합계")) total = r;
                    if (t.startsWith("조정 · 배송비")) adjustment = true;
                    if (t.equals("123-45-67890")) bizNo = true;
                }
            }
            assertThat(total).isNotNull();
            assertThat(total.getCell(InvoiceExcelWriter.TOTAL_SALE_COL).getNumericCellValue()).isEqualTo(150000);
            assertThat(total.getCell(InvoiceExcelWriter.TOTAL_ALLOCATED_COL).getNumericCellValue()).isEqualTo(120000);
            assertThat(total.getCell(InvoiceExcelWriter.TOTAL_OUTSTANDING_COL).getNumericCellValue()).isEqualTo(30000);
            assertThat(adjustment).isTrue();
            assertThat(bizNo).isTrue();
        }
    }
}
