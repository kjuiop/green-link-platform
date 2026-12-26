package com.greenlink.shopcore.domain.point;

import com.greenlink.shopcore.domain.point.model.PointRate;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class PointRateTest {

    @Test
    void 백분율은_지수_표기_없이_돌려준다() {
        assertThat(PointRate.toPercent(1000).toString()).isEqualTo("10");
        assertThat(PointRate.toPercent(10000).toString()).isEqualTo("100");
        assertThat(PointRate.toPercent(350).toString()).isEqualTo("3.5");
        assertThat(PointRate.toPercent(0).toString()).isEqualTo("0");
        assertThat(PointRate.toPercent(null)).isNull();
    }

    @Test
    void 백분율을_basis_point_로_바꾼다() {
        assertThat(PointRate.fromPercent(new BigDecimal("3.25"))).isEqualTo(325);
    }
}
