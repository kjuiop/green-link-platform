package com.greenlink.shopcore.domain.brand;

import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BrandBusinessInfoTest {

    private static BrandBusinessInfo of(String name, String bizNo, String phone) {
        return BrandBusinessInfo.of(1L, name, " 김대표 ", bizNo, "서울 ", phone, "국민", "123-45", " ", null);
    }

    @Test
    void 공백_하이픈을_정리하고_빈_값은_null() {
        BrandBusinessInfo i = of(" 꽃집 ", "123-45-67890", "02-123-4567");

        assertThat(i.businessName()).isEqualTo("꽃집");
        assertThat(i.ownerName()).isEqualTo("김대표");
        assertThat(i.bizNo()).isEqualTo("1234567890");
        assertThat(i.phone()).isEqualTo("021234567");
        assertThat(i.accountHolder()).isNull();
        assertThat(i.isEmpty()).isFalse();
    }

    @Test
    void 사업자번호_10자리_전화_8에서_11자리_숫자만() {
        assertCode(() -> of("꽃집", "123-45-6789", null));
        assertCode(() -> of("꽃집", "12345678901", null));
        assertCode(() -> of("꽃집", "12345a7890", null));
        assertCode(() -> of("꽃집", null, "1234567"));
        assertCode(() -> of("꽃집", null, "010123456789"));
        assertCode(() -> of("가".repeat(51), null, null));
    }

    @Test
    void 상호와_사업자번호가_없으면_비어_있다() {
        assertThat(of(null, null, "0212345678").isEmpty()).isTrue();
        assertThat(of(null, "1234567890", null).isEmpty()).isFalse();
        assertThat(BrandBusinessInfo.empty(1L).isEmpty()).isTrue();
    }

    private static void assertCode(Runnable r) {
        assertThatThrownBy(r::run).isInstanceOf(ShopBusinessException.class)
            .satisfies(e -> assertThat(((ShopBusinessException) e).getErrorCode())
                .isEqualTo(ShopErrorCode.BRAND_BUSINESS_INFO_INVALID));
    }
}
