package com.greenlink.shopcore.domain.order;

import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** 배송지 한 칸 표시(#1192) */
class ShopOrderDetailsTest {

    private static ShopOrderDetails of(String placeName, String address) {
        return new ShopOrderDetails("a", "01000000000", "b", null, address, null, null, null, null, placeName,
            null, null, null, null);
    }

    @Test
    void 장소명과_주소를_이어_붙인다() {
        assertThat(of("더채플", "서울 강남구 테헤란로 1").deliveryPlace()).isEqualTo("더채플 서울 강남구 테헤란로 1");
    }

    @Test
    void 한쪽만_있으면_그것만() {
        assertThat(of(null, "서울 강남구 성모병원").deliveryPlace()).isEqualTo("서울 강남구 성모병원");
        assertThat(of("성모병원", " ").deliveryPlace()).isEqualTo("성모병원");
        assertThat(of(null, null).deliveryPlace()).isNull();
    }

    @Test
    void 한쪽이_다른_쪽을_포함하면_긴_쪽_하나() {
        assertThat(of("성모병원", "서울 강남구 성모병원").deliveryPlace()).isEqualTo("서울 강남구 성모병원");
        assertThat(of("서울 강남구 성모병원", "성모병원").deliveryPlace()).isEqualTo("서울 강남구 성모병원");
    }
}
