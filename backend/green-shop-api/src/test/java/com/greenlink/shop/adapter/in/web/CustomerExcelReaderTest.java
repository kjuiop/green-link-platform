package com.greenlink.shop.adapter.in.web;

import com.greenlink.shopcore.application.customer.importing.ImportField;
import com.greenlink.shopcore.application.customer.importing.RawImportRow;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomerExcelReaderTest {

    private static byte[] xlsx(String[][] rows) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("고객");
            for (int r = 0; r < rows.length; r++) {
                Row row = sheet.createRow(r);
                for (int c = 0; c < rows[r].length; c++) {
                    if (rows[r][c] != null) {
                        row.createCell(c).setCellValue(rows[r][c]);
                    }
                }
            }
            wb.write(out);
            return out.toByteArray();
        }
    }

    @Test
    void 머리글로_칸을_찾고_카드_계좌_칸은_읽지_않는다() throws IOException {
        byte[] file = xlsx(new String[][]{
            {"고객 목록"},
            {"고객번호", "거래처명", "핸드폰", "직장주소", "우편번호", "홈주소", "우편번호", "신용카드번호", "계좌번호", "보내는분1", "보내는분 2"},
            {"101", "꽃집", "010-1111-2222", "서울 중구", "04524", "서울 마포구", "04001", "1234-5678-9012-3456", "110-123", "홍길동", "김철수"},
            {},
        });

        List<RawImportRow> rows = new CustomerExcelReader().read(new ByteArrayInputStream(file));

        assertThat(rows).hasSize(1);
        RawImportRow r = rows.getFirst();
        assertThat(r.rowNo()).isEqualTo(3);
        assertThat(r.values()).containsEntry(ImportField.LEGACY_NO, "101")
            .containsEntry(ImportField.MOBILE, "010-1111-2222")
            .containsEntry(ImportField.WORK_POSTAL, "04524")
            .containsEntry(ImportField.HOME_POSTAL, "04001")
            .containsEntry(ImportField.HOME_ADDRESS, "서울 마포구");
        assertThat(r.values().values()).doesNotContain("1234-5678-9012-3456", "110-123");
        assertThat(r.senders()).containsExactly("홍길동", "김철수");
    }

    @Test
    void 발주자1_2_칸을_모두_읽어_잇는다() throws IOException {
        byte[] file = xlsx(new String[][]{
            {"핸드폰", "발주자1", "발주자2", "발주자"},
            {"010-1111-2222", "김부장", "이과장", "김부장"},
            {"010-3333-4444", null, "박대리", null},
            {"010-5555-6666", "가".repeat(40), "나".repeat(40), null},
        });

        List<RawImportRow> rows = new CustomerExcelReader().read(new ByteArrayInputStream(file));

        assertThat(rows.get(0).values()).containsEntry(ImportField.ORDERER, "김부장, 이과장");
        assertThat(rows.get(1).values()).containsEntry(ImportField.ORDERER, "박대리");
        assertThat(rows.get(2).values().get(ImportField.ORDERER)).hasSize(ImportField.ORDERER.max());
    }

    @Test
    void 번호_머리글이_없으면_읽지_않는다() throws IOException {
        byte[] file = xlsx(new String[][]{{"이름", "주소"}, {"홍길동", "서울"}});
        assertThatThrownBy(() -> new CustomerExcelReader().read(new ByteArrayInputStream(file)))
            .isInstanceOf(ShopBusinessException.class);
    }

    @Test
    void 엑셀이_아닌_파일은_거부한다() {
        assertThatThrownBy(() -> new CustomerExcelReader().read(new ByteArrayInputStream("a,b".getBytes())))
            .isInstanceOf(ShopBusinessException.class);
    }
}
