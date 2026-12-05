package com.greenlink.shopcore.application.salesetting;

import com.greenlink.shopcore.application.salesetting.service.BrandSaleSettingQueryService;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class BrandSaleSettingQueryServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 10, 0);

    @Mock ShopBrandRepository brandRepository;
    @Mock BrandSaleSettingRepository repository;
    @InjectMocks BrandSaleSettingQueryService service;

    private static BrandSaleSetting setting(long id, Long salePrice, boolean display, boolean sellable, String category) {
        return BrandSaleSetting.of(id, 1L, 100 + id, 3L, salePrice, display, "가게", "상품" + id,
            category, (int) id, null, 50000, true, false, true, sellable, NOW);
    }

    private void brand() {
        given(brandRepository.findBySlug("ai-flower")).willReturn(Optional.of(ShopBrand.of(1L, 7L, "AI flower", "ai-flower", null)));
    }

    @Test
    void 노출_켜짐_판매가능_판매금액_있음_세_조건을_모두_만족한_상품만_나온다() {
        brand();
        given(repository.findExposedByBrandId(1L)).willReturn(List.of(
            setting(1, 60000L, true, true, "MEMORIAL"),
            setting(2, 60000L, true, false, "MEMORIAL"),
            setting(3, null, true, true, "MEMORIAL"),
            setting(4, 60000L, false, true, "MEMORIAL")));

        assertThat(service.listForCustomer("ai-flower")).extracting(BrandSaleSetting::getId).containsExactly(1L);
    }

    @Test
    void 판매금액이_온우림_가격_이하인_역마진_상품은_나오지_않는다() {
        brand();
        given(repository.findExposedByBrandId(1L)).willReturn(List.of(
            setting(1, 50001L, true, true, "MEMORIAL"),
            setting(2, 50000L, true, true, "MEMORIAL"),
            setting(3, 40000L, true, true, "MEMORIAL")));

        assertThat(service.listForCustomer("ai-flower")).extracting(BrandSaleSetting::getId).containsExactly(1L);
    }

    @Test
    void 슬러그는_공백과_대소문자를_정규화해_조회한다() {
        brand();
        given(repository.findExposedByBrandId(1L)).willReturn(List.of());

        assertThat(service.listForCustomer("  AI-Flower ")).isEmpty();
    }

    @Test
    void 카테고리_순서로_정렬되고_카테고리_없는_상품은_뒤로_간다() {
        brand();
        given(repository.findExposedByBrandId(1L)).willReturn(List.of(
            setting(1, 60000L, true, true, null),
            setting(2, 60000L, true, true, "WEDDING"),
            setting(3, 60000L, true, true, "CELEBRATION")));

        assertThat(service.listForCustomer("ai-flower")).extracting(BrandSaleSetting::getId).containsExactly(3L, 2L, 1L);
    }

    @Test
    void 없는_슬러그는_브랜드_없음_오류다() {
        given(brandRepository.findBySlug("nope")).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.listForCustomer("nope"))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.BRAND_NOT_FOUND));
    }
}
