package com.greenlink.shopcore.domain.vendorregion;

import com.greenlink.shopcore.domain.vendorregion.model.RegionNames;
import com.greenlink.shopcore.domain.vendorregion.model.VendorRegion;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RegionNamesTest {

    @Test
    void 정식_명칭은_약칭으로_모르는_표기는_그대로() {
        assertThat(RegionNames.normalizeSido(" 서울특별시 ")).isEqualTo("서울");
        assertThat(RegionNames.normalizeSido("경기도")).isEqualTo("경기");
        assertThat(RegionNames.normalizeSido("강원특별자치도")).isEqualTo("강원");
        assertThat(RegionNames.normalizeSido("전북특별자치도")).isEqualTo("전북");
        assertThat(RegionNames.normalizeSido("서울")).isEqualTo("서울");
        assertThat(RegionNames.normalizeSido("어딘가")).isEqualTo("어딘가");
        assertThat(RegionNames.normalizeSido(null)).isEmpty();
    }

    @Test
    void 온우림_지역을_저장용으로_맞춘다() {
        assertThat(RegionNames.normalize(3L, "서울특별시", "강남구")).isEqualTo(new VendorRegion(3L, "서울", "강남구"));
        assertThat(RegionNames.normalize(3L, "서울특별시", "전체")).isEqualTo(new VendorRegion(3L, "서울", "전체"));
        assertThat(RegionNames.normalize(3L, "세종특별자치시", "세종시")).isEqualTo(new VendorRegion(3L, "세종", "전체"));
        assertThat(RegionNames.normalize(3L, "경기도", " ")).isEqualTo(new VendorRegion(3L, "경기", "전체"));
        assertThat(RegionNames.normalize(3L, " ", "강남구")).isNull();
    }

    @Test
    void 지역_매칭() {
        List<VendorRegion> regions = List.of(new VendorRegion(3L, "서울", "강남구"), new VendorRegion(3L, "경기", "전체"));

        assertThat(RegionNames.matches(regions, "서울", "강남구")).isTrue();
        assertThat(RegionNames.matches(regions, "서울", "구로구")).isFalse();
        assertThat(RegionNames.matches(regions, "서울", "")).isTrue();
        assertThat(RegionNames.matches(regions, "경기", "수원시")).isTrue();
        assertThat(RegionNames.matches(regions, "부산", "")).isFalse();
    }

    @Test
    void 세종_요청은_시군구를_비운다() {
        assertThat(RegionNames.normalizeSigungu("세종", "세종시")).isEmpty();
        assertThat(RegionNames.normalizeSigungu("서울", " 구로구 ")).isEqualTo("구로구");
        assertThat(RegionNames.normalizeSigungu("서울", null)).isEmpty();
    }
}
