package com.greenlink.shopcore.application.customer.importing;

import com.greenlink.shopcore.domain.customer.model.CustomerExtras;
import com.greenlink.shopcore.domain.customer.model.CustomerProfile;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** 엑셀 가져오기 정리·합치기 규칙(#1220) */
class CustomerImportRulesTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 31, 10, 0);
    private final CustomerImportNormalizer normalizer = new CustomerImportNormalizer(2026);

    private static RawImportRow raw(int rowNo, Object... kv) {
        Map<ImportField, String> m = new EnumMap<>(ImportField.class);
        for (int i = 0; i < kv.length; i += 2) {
            m.put((ImportField) kv[i], (String) kv[i + 1]);
        }
        return new RawImportRow(rowNo, m, List.of());
    }

    @Test
    void 핸드폰이_없으면_전화번호를_번호로_쓴다() {
        ImportRow r = normalizer.normalize(raw(2, ImportField.TEL, "02-123-4567"));
        assertThat(r.phone()).isEqualTo("021234567");
        assertThat(r.error()).isNull();
    }

    @Test
    void 핸드폰이_있으면_핸드폰이_우선이고_전화번호는_따로_남는다() {
        ImportRow r = normalizer.normalize(raw(2, ImportField.MOBILE, "010-1111-2222", ImportField.TEL, "0212345678"));
        assertThat(r.phone()).isEqualTo("01011112222");
        assertThat(r.values()).containsEntry(ImportField.TEL, "0212345678");
    }

    @Test
    void 엑셀_숫자칸에서_빠진_앞자리_0을_붙인다() {
        assertThat(normalizer.normalize(raw(2, ImportField.MOBILE, "1011112222")).phone()).isEqualTo("01011112222");
    }

    @Test
    void 번호가_둘_다_없으면_오류_행() {
        ImportRow r = normalizer.normalize(raw(3, ImportField.COMPANY_NAME, "꽃집", ImportField.MOBILE, "12"));
        assertThat(r.phone()).isNull();
        assertThat(r.error()).contains("핸드폰");
    }

    @Test
    void 형식이_틀린_선택칸은_빼고_경고만_남긴다() {
        ImportRow r = normalizer.normalize(raw(2, ImportField.MOBILE, "01011112222", ImportField.EMAIL, "abc",
            ImportField.BIZ_NO, "123", ImportField.WORK_POSTAL, "123-456", ImportField.BIRTH_DATE, "모름"));
        assertThat(r.error()).isNull();
        assertThat(r.values()).doesNotContainKeys(ImportField.EMAIL, ImportField.BIZ_NO, ImportField.WORK_POSTAL,
            ImportField.BIRTH_DATE);
        assertThat(r.warnings()).hasSize(4);
    }

    @Test
    void 날짜는_여러_형식을_읽는다() {
        assertThat(normalizer.date("2019-03-02")).isEqualTo(LocalDate.of(2019, 3, 2));
        assertThat(normalizer.date("2019.3.2")).isEqualTo(LocalDate.of(2019, 3, 2));
        assertThat(normalizer.date("20190302")).isEqualTo(LocalDate.of(2019, 3, 2));
        assertThat(normalizer.date("800101")).isEqualTo(LocalDate.of(1980, 1, 1));
        assertThat(normalizer.date("250101")).isEqualTo(LocalDate.of(2025, 1, 1));
        assertThat(normalizer.date("2019-02-30")).isNull();
    }

    @Test
    void 포인트는_쉼표를_빼고_읽는다() {
        ImportRow r = normalizer.normalize(raw(2, ImportField.MOBILE, "01011112222", ImportField.POINTS, "1,500"));
        assertThat(r.points()).isEqualTo(1500);
    }

    @Test
    void 같은_번호는_하나로_합치고_빈칸은_채우고_다른값은_최근_행으로_덮어쓴다() {
        List<ImportRow> rows = List.of(
            normalizer.normalize(raw(2, ImportField.MOBILE, "01011112222", ImportField.COMPANY_NAME, "옛상호",
                ImportField.REGISTERED_ON, "2018-01-01", ImportField.LEGACY_NO, "100", ImportField.POINTS, "300",
                ImportField.NOTE, "단골")),
            normalizer.normalize(raw(5, ImportField.MOBILE, "010-1111-2222", ImportField.COMPANY_NAME, "새상호",
                ImportField.EMAIL, "a@b.co", ImportField.REGISTERED_ON, "2020-01-01", ImportField.LEGACY_NO, "200",
                ImportField.POINTS, "200", ImportField.NOTE, "리본 큰글씨")),
            normalizer.normalize(raw(3, ImportField.MOBILE, "01099998888")));

        List<ImportCustomer> merged = CustomerImportMerger.merge(rows);

        assertThat(merged).hasSize(2);
        ImportCustomer c = merged.getFirst();
        assertThat(c.rows()).containsExactly(2, 5);
        assertThat(c.values()).containsEntry(ImportField.COMPANY_NAME, "새상호")
            .containsEntry(ImportField.EMAIL, "a@b.co")
            .containsEntry(ImportField.LEGACY_NO, "100, 200");
        assertThat(c.points()).isEqualTo(500);
        assertThat(c.notes()).containsExactly("단골", "리본 큰글씨");
        assertThat(c.otherValues()).contains("거래처명: 옛상호");
        assertThat(c.changes()).extracting(FieldChange::action)
            .contains(FieldChange.Action.OVERWRITTEN, FieldChange.Action.FILLED);
    }

    @Test
    void 등록일자가_늦은_행이_위에_있어도_그_행_값이_남는다() {
        List<ImportRow> rows = List.of(
            normalizer.normalize(raw(2, ImportField.MOBILE, "01011112222", ImportField.COMPANY_NAME, "새상호",
                ImportField.REGISTERED_ON, "2022-01-01")),
            normalizer.normalize(raw(3, ImportField.MOBILE, "01011112222", ImportField.COMPANY_NAME, "옛상호",
                ImportField.REGISTERED_ON, "2015-01-01")));
        assertThat(CustomerImportMerger.merge(rows).getFirst().values())
            .containsEntry(ImportField.COMPANY_NAME, "새상호");
    }

    @Test
    void 새_고객은_대표자명을_이름으로_하고_고객구분은_매핑을_따른다() {
        ImportCustomer c = CustomerImportMerger.merge(List.of(normalizer.normalize(raw(2,
            ImportField.MOBILE, "01011112222", ImportField.CEO_NAME, "홍길동", ImportField.COMPANY_NAME, "길동상사",
            ImportField.SEGMENT, "거래처", ImportField.ANNIVERSARY, "2001-05-05")))).getFirst();

        assertThat(CustomerImportApplier.nameFor(c)).isEqualTo("홍길동");
        assertThat(CustomerImportApplier.segmentFor(c, Map.of("거래처", ShopCustomerSegment.BUSINESS)))
            .isEqualTo(ShopCustomerSegment.BUSINESS);
        CustomerImportApplier.Result r = CustomerImportApplier.forNew(c, ShopCustomerSegment.BUSINESS);
        assertThat(r.profile().companyName()).isEqualTo("길동상사");
        assertThat(r.extras().ceoName()).isEqualTo("홍길동");
        assertThat(r.extras().anniversary()).isEqualTo(LocalDate.of(2001, 5, 5));
    }

    @Test
    void 화원_매핑은_받지_않고_사업자번호로_정한다() {
        ImportCustomer c = CustomerImportMerger.merge(List.of(normalizer.normalize(raw(2,
            ImportField.MOBILE, "01011112222", ImportField.SEGMENT, "화원")))).getFirst();
        assertThat(CustomerImportApplier.segmentFor(c, Map.of("화원", ShopCustomerSegment.FLORIST)))
            .isEqualTo(ShopCustomerSegment.PERSONAL);
    }

    @Test
    void 기존_고객은_등록된_값을_지키고_빈칸만_채우며_다른값은_메모로_남긴다() {
        ShopCustomer existing = ShopCustomer.registered(1L, 7L, "01011112222", "김고객",
            CustomerProfile.basic(ShopCustomerSegment.BUSINESS, "지금상호", null, null, null, null), 9L, "직원", NOW);
        CustomerExtras extras = new CustomerExtras("50", null, null, null, null, null, null, null, null, null, null,
            null, null, null, null, null, List.of("가나다"));
        ImportCustomer c = CustomerImportMerger.merge(List.of(normalizer.normalize(new RawImportRow(2,
            Map.of(ImportField.MOBILE, "01011112222", ImportField.COMPANY_NAME, "엑셀상호",
                ImportField.EMAIL, "x@y.kr", ImportField.LEGACY_NO, "77"), List.of("가나다", "라마바"))))).getFirst();

        CustomerImportApplier.Result r = CustomerImportApplier.forExisting(c, existing, extras);

        assertThat(r.profile().companyName()).isEqualTo("지금상호");
        assertThat(r.profile().email()).isEqualTo("x@y.kr");
        assertThat(r.profile().segment()).isEqualTo(ShopCustomerSegment.BUSINESS);
        assertThat(r.extras().legacyNo()).isEqualTo("50, 77");
        assertThat(r.extras().senderNames()).containsExactly("가나다", "라마바");
        assertThat(r.memoBlock()).contains("거래처명: 엑셀상호");
        assertThat(r.changes()).extracting(FieldChange::action)
            .contains(FieldChange.Action.KEPT, FieldChange.Action.FILLED);
    }

    @Test
    void 메모_블록은_두_번_붙지_않는다() {
        String once = CustomerImportApplier.appendMemo("기존 메모", "[엑셀 이관]\n단골");
        assertThat(CustomerImportApplier.appendMemo(once, "[엑셀 이관]\n단골")).isEqualTo(once);
        assertThat(once).isEqualTo("기존 메모\n\n[엑셀 이관]\n단골");
    }
}
