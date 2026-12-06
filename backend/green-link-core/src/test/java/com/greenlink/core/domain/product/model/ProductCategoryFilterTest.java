package com.greenlink.core.domain.product.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductCategoryFilterTest {

    @Test
    void 비어_있으면_전체() {
        assertThat(ProductCategoryFilter.parse(null)).isNull();
        assertThat(ProductCategoryFilter.parse(" ")).isNull();
        assertThat(ProductCategoryFilter.categoryOf(null)).isNull();
        assertThat(ProductCategoryFilter.noneOnlyOf(null)).isFalse();
    }

    @Test
    void 종류_이름이면_그_종류만() {
        ProductCategoryFilter filter = ProductCategoryFilter.parse("BONSAI");
        assertThat(ProductCategoryFilter.categoryOf(filter)).isEqualTo(ProductCategory.BONSAI);
        assertThat(ProductCategoryFilter.noneOnlyOf(filter)).isFalse();
    }

    @Test
    void NONE_이면_종류_미지정만() {
        ProductCategoryFilter filter = ProductCategoryFilter.parse("NONE");
        assertThat(ProductCategoryFilter.categoryOf(filter)).isNull();
        assertThat(ProductCategoryFilter.noneOnlyOf(filter)).isTrue();
    }

    @Test
    void 모르는_값과_동시_지정은_거부() {
        assertThatThrownBy(() -> ProductCategoryFilter.parse("TREE")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ProductCategoryFilter(ProductCategory.FLOWER, true))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
