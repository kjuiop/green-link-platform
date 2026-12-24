package com.greenlink.shopcore.domain.ownproduct;

import com.greenlink.shopcore.domain.ownproduct.model.OwnProduct;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductCategory;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OwnProductTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 10, 0);

    private static OwnProduct.Fields fields(String code, String name, Long price) {
        return new OwnProduct.Fields(code, name, OwnProductCategory.FUNERAL_WREATH, " 특대 ", price, 80000L, null);
    }

    private static void assertInvalid(OwnProduct.Fields f) {
        assertThatThrownBy(() -> OwnProduct.create(1L, f, "김관리", NOW))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.OWN_PRODUCT_INVALID));
    }

    @Test
    void 등록하면_앞뒤_공백을_정리하고_빈_코드는_없음으로_사용_중으로_만든다() {
        OwnProduct p = OwnProduct.create(1L, fields("  ", " 근조 3단 ", 120000L), "김관리", NOW);

        assertThat(p.getCode()).isNull();
        assertThat(p.getName()).isEqualTo("근조 3단");
        assertThat(p.getSpec()).isEqualTo("특대");
        assertThat(p.isActive()).isTrue();
        assertThat(p.getPriceBand()).isEqualTo(10);
        assertThat(p.getUpdatedByName()).isEqualTo("김관리");
        assertThat(p.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void 상품명_카테고리_판매가는_필수이고_길이와_가격_범위를_넘으면_거부한다() {
        assertInvalid(fields(null, " ", 1000L));
        assertInvalid(fields(null, "근조", null));
        assertInvalid(new OwnProduct.Fields(null, "근조", null, null, 1000L, null, null));
        assertInvalid(fields(null, "가".repeat(OwnProduct.NAME_MAX + 1), 1000L));
        assertInvalid(fields("C".repeat(OwnProduct.CODE_MAX + 1), "근조", 1000L));
        assertInvalid(fields(null, "근조", -1L));
        assertInvalid(fields(null, "근조", OwnProduct.PRICE_MAX + 1));
        assertInvalid(new OwnProduct.Fields(null, "근조", OwnProductCategory.OTHER, null, 1000L, -1L, null));
        assertInvalid(new OwnProduct.Fields(null, "근조", OwnProductCategory.OTHER, null, 1000L, null,
            "가".repeat(OwnProduct.MEMO_MAX + 1)));
        // 경계값은 통과
        assertThat(OwnProduct.create(1L, fields(null, "가".repeat(OwnProduct.NAME_MAX), OwnProduct.PRICE_MAX), null, NOW)
            .getSalePrice()).isEqualTo(OwnProduct.PRICE_MAX);
        assertThat(OwnProduct.create(1L, fields(null, "무료", 0L), null, NOW).getSalePrice()).isZero();
    }

    @ParameterizedTest
    @CsvSource({"0,3", "29999,3", "30000,3", "39999,3", "40000,4", "99999,9", "100000,10", "199999,10", "200000,20",
        "399999,30", "400000,40", "5000000,40"})
    void 가격대는_만원_단위로_나눈다(long price, int band) {
        assertThat(OwnProduct.priceBand(price)).isEqualTo(band);
    }

    @Test
    void 수정하면_바뀐_항목만_알려주고_가격대를_다시_계산한다() {
        OwnProduct p = OwnProduct.create(1L, fields("W-01", "근조 3단", 120000L), "김관리", NOW);

        var changes = p.update(new OwnProduct.Fields("W-01", "근조 3단", OwnProductCategory.FUNERAL_WREATH, "특대",
            250000L, 80000L, "리본 포함"), "이직원", NOW.plusHours(1));

        assertThat(changes).containsExactly("판매가 120,000원→250,000원", "메모");
        assertThat(p.getPriceBand()).isEqualTo(20);
        assertThat(p.getUpdatedByName()).isEqualTo("이직원");
        assertThat(p.getUpdatedAt()).isEqualTo(NOW.plusHours(1));
    }

    @Test
    void 아무것도_안_바꾸면_수정_정보도_그대로다() {
        OwnProduct p = OwnProduct.create(1L, fields("W-01", "근조 3단", 120000L), "김관리", NOW);

        assertThat(p.update(fields(" W-01 ", "근조 3단", 120000L), "이직원", NOW.plusHours(1))).isEmpty();
        assertThat(p.getUpdatedByName()).isEqualTo("김관리");
        assertThat(p.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void 잘못된_수정은_원래_값을_건드리지_않는다() {
        OwnProduct p = OwnProduct.create(1L, fields("W-01", "근조 3단", 120000L), "김관리", NOW);
        assertThatThrownBy(() -> p.update(fields("W-01", "", 1000L), "이직원", NOW))
            .isInstanceOf(ShopBusinessException.class);
        assertThat(p.getName()).isEqualTo("근조 3단");
        assertThat(p.getSalePrice()).isEqualTo(120000L);
    }

    @Test
    void 중지와_재사용은_상태가_바뀔_때만_true() {
        OwnProduct p = OwnProduct.create(1L, fields(null, "근조 3단", 120000L), "김관리", NOW);

        assertThat(p.changeActive(true, "이직원", NOW.plusHours(1))).isFalse();
        assertThat(p.getUpdatedByName()).isEqualTo("김관리");
        assertThat(p.changeActive(false, "이직원", NOW.plusHours(1))).isTrue();
        assertThat(p.isActive()).isFalse();
        assertThat(p.getUpdatedByName()).isEqualTo("이직원");
        assertThat(p.changeActive(true, "박직원", NOW.plusHours(2))).isTrue();
        assertThat(p.isActive()).isTrue();
    }

    @org.junit.jupiter.api.Test
    void 사진을_바꾸면_예전_key_를_돌려주고_수정자를_남긴다() {
        OwnProduct p = OwnProduct.create(1L, fields("W-01", "근조 3단", 120000L), "김관리", NOW);
        assertThat(p.changePhoto("shop/own-products/1/a.jpg", "이직원", NOW.plusHours(1))).isNull();
        assertThat(p.changePhoto("shop/own-products/1/b.jpg", "박직원", NOW.plusHours(2)))
            .isEqualTo("shop/own-products/1/a.jpg");
        assertThat(p.getPhotoKey()).isEqualTo("shop/own-products/1/b.jpg");
        assertThat(p.getUpdatedByName()).isEqualTo("박직원");
        assertThat(p.getUpdatedAt()).isEqualTo(NOW.plusHours(2));
        assertThatThrownBy(() -> p.changePhoto(" ", "박직원", NOW)).isInstanceOf(
            com.greenlink.shopcore.global.exception.ShopBusinessException.class);
    }

    @org.junit.jupiter.api.Test
    void 사진을_지우면_지운_key_없으면_null_이고_그대로다() {
        OwnProduct p = OwnProduct.create(1L, fields("W-01", "근조 3단", 120000L), "김관리", NOW);
        assertThat(p.clearPhoto("이직원", NOW.plusHours(1))).isNull();
        assertThat(p.getUpdatedByName()).isEqualTo("김관리");
        p.changePhoto("shop/own-products/1/a.jpg", "이직원", NOW.plusHours(1));
        assertThat(p.clearPhoto("박직원", NOW.plusHours(2))).isEqualTo("shop/own-products/1/a.jpg");
        assertThat(p.getPhotoKey()).isNull();
        assertThat(p.getUpdatedByName()).isEqualTo("박직원");
    }
}
