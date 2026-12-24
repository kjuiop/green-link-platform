package com.greenlink.shopcore.application.salesetting;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.salesetting.dto.BulkMarginCommand;
import com.greenlink.shopcore.application.salesetting.dto.BulkMarginCommand.Mode;
import com.greenlink.shopcore.application.salesetting.dto.BulkMarginPreview;
import com.greenlink.shopcore.application.salesetting.dto.SaleSettingFilter;
import com.greenlink.shopcore.application.salesetting.dto.SaleSettingFilter.Status;
import com.greenlink.shopcore.application.salesetting.service.BrandSaleSettingManagementService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BrandSaleSettingManagementServiceTest {

    private static final ManagementActor ACTOR = new ManagementActor(50L, 7L, ShopRole.PARTNER_ADMIN);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 10, 0);

    @Mock BrandSaleSettingRepository repository;
    @Mock BrandAccessUseCase brandAccess;
    @Mock com.greenlink.shopcore.application.audit.service.AuditRecorder audit;
    @InjectMocks BrandSaleSettingManagementService service;

    private static BrandSaleSetting setting(long id, long vendorId, String name, long onurimPrice, Long salePrice,
                                            boolean display, boolean deleted, boolean sellable) {
        return BrandSaleSetting.of(id, 1L, 100 + id, vendorId, salePrice, display, "가게" + vendorId, name,
            "MEMORIAL", (int) id, null, onurimPrice, true, deleted, true, sellable, NOW);
    }

    private static BulkMarginCommand percent(Long vendorId, List<Long> ids, String value, boolean overwrite) {
        return new BulkMarginCommand(vendorId, ids, Mode.PERCENT, new BigDecimal(value), overwrite);
    }

    @Test
    void 목록은_수주사_상태_키워드로_필터링된다() {
        given(repository.findAllByBrandId(1L)).willReturn(List.of(
            setting(1, 3, "근조화환", 50000, null, false, false, true),
            setting(2, 3, "축하화환", 40000, 30000L, true, false, true),
            setting(3, 4, "근조3단", 60000, 70000L, true, false, false)));

        assertThat(service.list(ACTOR, 1L, new SaleSettingFilter(3L, Status.ALL, null, 0, 50)).items())
            .extracting(BrandSaleSetting::getId).containsExactly(1L, 2L);
        assertThat(service.list(ACTOR, 1L, new SaleSettingFilter(null, Status.NO_SALE_PRICE, null, 0, 50)).items())
            .extracting(BrandSaleSetting::getId).containsExactly(1L);
        assertThat(service.list(ACTOR, 1L, new SaleSettingFilter(null, Status.REVERSE_MARGIN, null, 0, 50)).items())
            .extracting(BrandSaleSetting::getId).containsExactly(2L);
        assertThat(service.list(ACTOR, 1L, new SaleSettingFilter(null, Status.UNSELLABLE, null, 0, 50)).items())
            .extracting(BrandSaleSetting::getId).containsExactly(3L);
        assertThat(service.list(ACTOR, 1L, new SaleSettingFilter(null, Status.DISPLAYED, null, 0, 50)).items())
            .extracting(BrandSaleSetting::getId).containsExactly(2L, 3L);
        assertThat(service.list(ACTOR, 1L, new SaleSettingFilter(null, Status.ALL, " 근조 ", 0, 50)).items())
            .extracting(BrandSaleSetting::getId).containsExactly(1L, 3L);
    }

    @Test
    void 목록은_페이지로_잘리고_전체_건수를_돌려준다() {
        given(repository.findAllByBrandId(1L)).willReturn(List.of(
            setting(1, 3, "a", 1000, null, false, false, true),
            setting(2, 3, "b", 1000, null, false, false, true),
            setting(3, 3, "c", 1000, null, false, false, true)));

        var page = service.list(ACTOR, 1L, new SaleSettingFilter(null, Status.ALL, null, 1, 2));

        assertThat(page.total()).isEqualTo(3);
        assertThat(page.items()).extracting(BrandSaleSetting::getId).containsExactly(3L);
    }

    @Test
    void 브랜드_접근_권한이_없으면_모든_작업이_거부된다() {
        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED))
            .given(brandAccess).requireAccess(50L, ShopRole.PARTNER_ADMIN, 7L, 1L);

        assertThatThrownBy(() -> service.list(ACTOR, 1L, new SaleSettingFilter(null, null, null, 0, 50)))
            .isInstanceOf(ShopBusinessException.class);
        assertThatThrownBy(() -> service.updateSale(ACTOR, 1L, 1L, 1000L, false))
            .isInstanceOf(ShopBusinessException.class);
        assertThatThrownBy(() -> service.applyBulkMargin(ACTOR, 1L, percent(3L, null, "10", false)))
            .isInstanceOf(ShopBusinessException.class);
        verify(repository, never()).save(any());
        verify(repository, never()).saveAll(anyCollection());
    }

    @Test
    void 판매금액_수정은_저장되고_다른_브랜드_항목은_찾지_못한다() {
        BrandSaleSetting s = setting(1, 3, "근조화환", 50000, null, false, false, true);
        given(repository.findByIdAndBrandId(1L, 1L)).willReturn(Optional.of(s));
        given(repository.findByIdAndBrandId(9L, 1L)).willReturn(Optional.empty());
        given(repository.save(s)).willReturn(s);

        BrandSaleSetting result = service.updateSale(ACTOR, 1L, 1L, 60000L, true);

        assertThat(result.getSalePrice()).isEqualTo(60000L);
        assertThat(result.isDisplayYn()).isTrue();
        assertThatThrownBy(() -> service.updateSale(ACTOR, 1L, 9L, 60000L, true))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.SALE_SETTING_NOT_FOUND));
    }

    @Test
    void 판매금액_없이_노출을_켤_수_없다() {
        BrandSaleSetting s = setting(1, 3, "근조화환", 50000, null, false, false, true);
        given(repository.findByIdAndBrandId(1L, 1L)).willReturn(Optional.of(s));

        assertThatThrownBy(() -> service.updateSale(ACTOR, 1L, 1L, null, true))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.SALE_SETTING_SALE_PRICE_REQUIRED));
        verify(repository, never()).save(any());
    }

    @Test
    void 일괄_마진_퍼센트는_100원_단위로_올림된다() {
        assertThat(previewPrice(53000, new BulkMarginCommand(3L, null, Mode.PERCENT, new BigDecimal("20"), false))).isEqualTo(63600L);
        assertThat(previewPrice(53010, new BulkMarginCommand(3L, null, Mode.PERCENT, new BigDecimal("20"), false))).isEqualTo(63700L);
        assertThat(previewPrice(53000, new BulkMarginCommand(3L, null, Mode.PERCENT, new BigDecimal("0.5"), false))).isEqualTo(53300L);
    }

    @Test
    void 일괄_마진_정액은_온우림_가격에_더한다() {
        assertThat(previewPrice(53000, new BulkMarginCommand(3L, null, Mode.FIXED, new BigDecimal("5000.2"), false))).isEqualTo(58001L);
    }

    private long previewPrice(long onurimPrice, BulkMarginCommand command) {
        given(repository.findAllByBrandId(1L)).willReturn(List.of(setting(1, 3, "A", onurimPrice, null, false, false, true)));
        return service.previewBulkMargin(ACTOR, 1L, command).items().get(0).newSalePrice();
    }

    @Test
    void 미리보기는_저장하지_않고_덮어쓰기_꺼짐이면_판매금액_없는_항목만_대상이다() {
        given(repository.findAllByBrandId(1L)).willReturn(List.of(
            setting(1, 3, "A", 50000, null, false, false, true),
            setting(2, 3, "B", 40000, 45000L, true, false, true),
            setting(3, 3, "삭제됨", 30000, null, false, true, false),
            setting(4, 4, "다른수주사", 30000, null, false, false, true)));

        BulkMarginPreview preview = service.previewBulkMargin(ACTOR, 1L, percent(3L, null, "10", false));

        assertThat(preview.items()).extracting(BulkMarginPreview.Item::id).containsExactly(1L);
        assertThat(preview.items().get(0).newSalePrice()).isEqualTo(55000L);
        assertThat(preview.targetCount()).isEqualTo(1);
        assertThat(preview.skippedCount()).isEqualTo(2);
        verify(repository, never()).saveAll(anyCollection());
    }

    @Test
    void 덮어쓰기_켜짐이면_기존_판매금액도_재계산하고_삭제된_상품은_제외한다() {
        BrandSaleSetting a = setting(1, 3, "A", 50000, 45000L, true, false, true);
        BrandSaleSetting deleted = setting(3, 3, "삭제됨", 30000, 31000L, false, true, false);
        given(repository.findAllByBrandId(1L)).willReturn(List.of(a, deleted));

        int updated = service.applyBulkMargin(ACTOR, 1L, percent(3L, null, "10", true));

        assertThat(updated).isEqualTo(1);
        assertThat(a.getSalePrice()).isEqualTo(55000L);
        assertThat(a.isDisplayYn()).isTrue();
        assertThat(deleted.getSalePrice()).isEqualTo(31000L);
        verify(repository).saveAll(List.of(a));
    }

    @Test
    void 선택_상품_대상_일괄_마진은_선택한_항목만_바꾼다() {
        BrandSaleSetting a = setting(1, 3, "A", 50000, null, false, false, true);
        given(repository.findAllByIdInAndBrandId(List.of(1L), 1L)).willReturn(List.of(a));

        int updated = service.applyBulkMargin(ACTOR, 1L,
            new BulkMarginCommand(null, List.of(1L), Mode.FIXED, new BigDecimal("3000"), false));

        assertThat(updated).isEqualTo(1);
        assertThat(a.getSalePrice()).isEqualTo(53000L);
        assertThat(a.isDisplayYn()).isFalse();
    }

    @Test
    void 다른_브랜드_항목이_섞이면_전체가_거부된다() {
        given(repository.findAllByIdInAndBrandId(List.of(1L, 2L), 1L))
            .willReturn(List.of(setting(1, 3, "A", 50000, null, false, false, true)));

        assertThatThrownBy(() -> service.applyBulkMargin(ACTOR, 1L,
            new BulkMarginCommand(null, List.of(1L, 2L), Mode.FIXED, new BigDecimal("3000"), false)))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.SALE_SETTING_NOT_FOUND));
        verify(repository, never()).saveAll(anyCollection());
    }

    @Test
    void 잘못된_일괄_마진_요청은_거부된다() {
        assertBulkInvalid(percent(null, null, "10", false));
        assertBulkInvalid(percent(3L, List.of(1L), "10", false));
        assertBulkInvalid(percent(3L, null, "0", false));
        assertBulkInvalid(percent(3L, null, "-5", false));
        assertBulkInvalid(percent(3L, null, "1001", false));
        assertBulkInvalid(new BulkMarginCommand(3L, null, null, new BigDecimal("10"), false));
        assertBulkInvalid(new BulkMarginCommand(3L, null, Mode.FIXED, null, false));
        assertBulkInvalid(new BulkMarginCommand(3L, null, Mode.FIXED, new BigDecimal("1000000001"), false));
        assertBulkInvalid(new BulkMarginCommand(3L, null, Mode.FIXED, new BigDecimal("99999999999999999999"), false));
    }

    @Test
    void 계산_결과가_판매금액_상한을_넘으면_거부된다() {
        given(repository.findAllByBrandId(1L)).willReturn(List.of(setting(1, 3, "A", 53000, null, false, false, true)));

        assertBulkInvalid(new BulkMarginCommand(3L, null, Mode.FIXED, new BigDecimal("999990000"), false));
        verify(repository, never()).saveAll(anyCollection());
    }

    private void assertBulkInvalid(BulkMarginCommand command) {
        assertThatThrownBy(() -> service.previewBulkMargin(ACTOR, 1L, command))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.SALE_SETTING_BULK_INVALID));
    }

    @Test
    void 수주사_옵션은_중복_없이_이름순으로_나온다() {
        given(repository.findAllByBrandId(1L)).willReturn(List.of(
            setting(1, 4, "A", 1000, null, false, false, true),
            setting(2, 3, "B", 1000, null, false, false, true),
            setting(3, 3, "C", 1000, null, false, false, true)));

        assertThat(service.listVendors(ACTOR, 1L)).extracting(v -> v.companyId()).containsExactly(3L, 4L);
    }

    @Test
    void 판매가를_바꾸면_전후_금액을_감사_로그에_남기고_같으면_남기지_않는다() {
        BrandSaleSetting s1 = setting(1, 3, "근조화환", 50000, 55000L, true, false, true);
        given(repository.findByIdAndBrandId(1L, 1L)).willReturn(java.util.Optional.of(s1));

        service.updateSale(ACTOR, 1L, 1L, 60000L, false);
        service.updateSale(ACTOR, 1L, 1L, 60000L, false);

        org.mockito.ArgumentCaptor<com.greenlink.shopcore.application.audit.dto.AuditEntry> audited =
            org.mockito.ArgumentCaptor.forClass(com.greenlink.shopcore.application.audit.dto.AuditEntry.class);
        org.mockito.Mockito.verify(audit, org.mockito.Mockito.times(1)).record(audited.capture());
        assertThat(audited.getValue().summary()).isEqualTo("근조화환 · 55,000원 → 60,000원(숨김)");
        assertThat(audited.getValue().brandId()).isEqualTo(1L);
    }
}
