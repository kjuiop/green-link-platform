package com.greenlink.core.domain.product.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductClassificationTest {

    @Test
    void 가격대_경계() {
        assertThat(PriceBand.of(0)).isEqualTo(PriceBand.UNDER_3);
        assertThat(PriceBand.of(29_999)).isEqualTo(PriceBand.UNDER_3);
        assertThat(PriceBand.of(30_000)).isEqualTo(PriceBand.W3);
        assertThat(PriceBand.of(39_999)).isEqualTo(PriceBand.W3);
        assertThat(PriceBand.of(40_000)).isEqualTo(PriceBand.W4);
        assertThat(PriceBand.of(99_999)).isEqualTo(PriceBand.W9);
        assertThat(PriceBand.of(100_000)).isEqualTo(PriceBand.W10);
        assertThat(PriceBand.of(199_999)).isEqualTo(PriceBand.W10);
        assertThat(PriceBand.of(200_000)).isEqualTo(PriceBand.W20);
        assertThat(PriceBand.of(399_999)).isEqualTo(PriceBand.W30);
        assertThat(PriceBand.of(400_000)).isEqualTo(PriceBand.W40);
        assertThat(PriceBand.of(5_000_000)).isEqualTo(PriceBand.W40);
    }

    @Test
    void 상품군별_분류_방식() {
        assertThat(PriceBand.appliesTo(ProductCategory.ANNIVERSARY)).isTrue();
        assertThat(PriceBand.appliesTo(ProductCategory.RICE_WREATH)).isTrue();
        assertThat(PriceBand.appliesTo(ProductCategory.INDOOR)).isFalse();
        assertThat(PriceBand.appliesTo(ProductCategory.BONSAI)).isFalse();
        assertThat(PriceCeiling.appliesTo(ProductCategory.BONSAI)).isTrue();
        assertThat(ProductClassification.priceBand(ProductCategory.MEMORIAL, 38_000)).isEqualTo("W3");
        assertThat(ProductClassification.priceBand(ProductCategory.INDOOR, 38_000)).isNull();
        assertThat(ProductClassification.priceCeiling(ProductCategory.BONSAI, 150_000)).isEqualTo(200_000L);
        assertThat(ProductClassification.priceCeiling(ProductCategory.BONSAI, 100_000)).isEqualTo(100_000L);
        assertThat(ProductClassification.priceCeiling(ProductCategory.BONSAI, 300_001)).isNull();
        assertThat(ProductClassification.priceCeiling(ProductCategory.FLOWER, 50_000)).isNull();
    }

    @Test
    void 검색_조건은_하나만_허용하고_모르는_값은_거부한다() {
        assertThat(ProductFilter.parse(null, " ", null)).isNull();
        assertThat(ProductFilter.parse("LARGE", null, null).size().size()).isEqualTo(ProductSize.LARGE);
        assertThat(ProductFilter.parse("UNCLASSIFIED", null, null).size().unclassified()).isTrue();
        assertThat(ProductFilter.parse(null, "W10", null).band()).isEqualTo(PriceBand.W10);
        assertThat(ProductFilter.parse(null, null, 200_000L).ceiling()).isEqualTo(200_000L);
        assertThatThrownBy(() -> ProductFilter.parse(null, null, 150_000L)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ProductFilter.parse(null, "W11", null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ProductFilter.parse("LARGE", "W3", null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 자체_관엽만_크기를_저장하고_종류를_바꾸면_비운다() {
        Product own = Product.createOwn(1L, "고무나무", 80_000, null, 0, ProductCategory.INDOOR, ProductSize.SMALL);
        assertThat(own.getSizeClass()).isEqualTo(ProductSize.SMALL);
        own.update("고무나무", 80_000, null, 0, ProductCategory.FLOWER, ProductSize.SMALL);
        assertThat(own.getSizeClass()).isNull();
        assertThat(Product.createOwn(1L, "분재", 90_000, null, 0, ProductCategory.BONSAI, ProductSize.LARGE).getSizeClass())
                .isNull();
    }
}
