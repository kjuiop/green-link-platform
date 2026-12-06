package com.greenlink.core.domain.product.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BaseProductSizeTest {

    @Test
    void 관엽만_크기_분류를_저장한다() {
        assertThat(BaseProduct.create("뱅갈고무나무", 80000, null, 1, ProductCategory.INDOOR, ProductSize.LARGE)
            .getSizeClass()).isEqualTo(ProductSize.LARGE);
        assertThat(BaseProduct.create("근조화환", 50000, null, 1, ProductCategory.MEMORIAL, ProductSize.LARGE)
            .getSizeClass()).isNull();
    }

    @Test
    void 관엽이_아닌_종류로_바꾸면_분류를_비우고_관엽은_미분류로_둘_수_있다() {
        BaseProduct p = BaseProduct.create("고무나무", 50000, null, 1, ProductCategory.INDOOR, ProductSize.SMALL);

        p.update("고무나무", 50000, null, 1, ProductCategory.INDOOR, null);
        assertThat(p.getSizeClass()).isNull();

        p.update("고무나무", 50000, null, 1, ProductCategory.INDOOR, ProductSize.MEDIUM);
        p.update("동양란", 50000, null, 1, ProductCategory.ORCHID_EAST, ProductSize.MEDIUM);
        assertThat(p.getSizeClass()).isNull();
    }

    @Test
    void 검색_조건은_분류_미분류_없음을_구분하고_모르는_값은_거부한다() {
        assertThat(ProductSizeFilter.parse(null)).isNull();
        assertThat(ProductSizeFilter.parse("")).isNull();
        assertThat(ProductSizeFilter.parse("UNCLASSIFIED").unclassified()).isTrue();
        assertThat(ProductSizeFilter.parse("XLARGE").size()).isEqualTo(ProductSize.XLARGE);
        assertThatThrownBy(() -> ProductSizeFilter.parse("HUGE")).isInstanceOf(IllegalArgumentException.class);
    }
}
