package com.greenlink.shopcore.domain.salesetting;

import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.model.OnurimProductSnapshot;
import com.greenlink.shopcore.global.exception.ErrorCode;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BrandSaleSettingTest {

    private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 1, 10, 0);
    private static final LocalDateTime T1 = T0.plusMinutes(10);

    static OnurimProductSnapshot snapshot(long price, boolean enabled, boolean deleted, boolean vendorAvailable) {
        return new OnurimProductSnapshot(10L, 3L, "가게A", "근조화환", "MEMORIAL", 1, "메모", price,
            enabled, deleted, vendorAvailable);
    }

    private void assertCode(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }

    @Test
    void 새로_만들면_노출은_꺼져_있고_판매금액은_비어있다() {
        BrandSaleSetting s = BrandSaleSetting.create(1L, snapshot(53000, true, false, true), T0);

        assertThat(s.isDisplayYn()).isFalse();
        assertThat(s.getSalePrice()).isNull();
        assertThat(s.isSellable()).isTrue();
        assertThat(s.getLastSyncedAt()).isEqualTo(T0);
        assertThat(s.isExposedToCustomer()).isFalse();
    }

    @Test
    void 삭제_숨김_영업불가_중_하나라도_해당하면_판매_불가다() {
        assertThat(BrandSaleSetting.create(1L, snapshot(1, true, true, true), T0).isSellable()).isFalse();
        assertThat(BrandSaleSetting.create(1L, snapshot(1, false, false, true), T0).isSellable()).isFalse();
        assertThat(BrandSaleSetting.create(1L, snapshot(1, true, false, false), T0).isSellable()).isFalse();
    }

    @Test
    void 스냅샷을_반영해도_판매금액과_노출_설정은_바뀌지_않는다() {
        BrandSaleSetting s = BrandSaleSetting.create(1L, snapshot(53000, true, false, true), T0);
        s.changeSale(70000L, true);

        boolean changed = s.applySnapshot(snapshot(60000, false, false, true), T1);

        assertThat(changed).isTrue();
        assertThat(s.getOnurimPrice()).isEqualTo(60000);
        assertThat(s.isSellable()).isFalse();
        assertThat(s.getSalePrice()).isEqualTo(70000L);
        assertThat(s.isDisplayYn()).isTrue();
        assertThat(s.getLastSyncedAt()).isEqualTo(T1);
    }

    @Test
    void 복구되면_판매_가능으로_돌아오고_노출_설정은_그대로다() {
        BrandSaleSetting s = BrandSaleSetting.create(1L, snapshot(53000, true, false, true), T0);
        s.changeSale(70000L, true);
        s.applySnapshot(snapshot(53000, true, true, true), T1);
        assertThat(s.isSellable()).isFalse();

        s.applySnapshot(snapshot(53000, true, false, true), T1.plusMinutes(10));

        assertThat(s.isSellable()).isTrue();
        assertThat(s.isDisplayYn()).isTrue();
        assertThat(s.isExposedToCustomer()).isTrue();
    }

    @Test
    void 스냅샷이_같으면_변경_없음으로_시각도_유지된다() {
        BrandSaleSetting s = BrandSaleSetting.create(1L, snapshot(53000, true, false, true), T0);

        assertThat(s.applySnapshot(snapshot(53000, true, false, true), T1)).isFalse();
        assertThat(s.getLastSyncedAt()).isEqualTo(T0);
    }

    @Test
    void 목록에서_사라진_상품은_삭제_판매불가로_표시되고_두번째는_변경_없다() {
        BrandSaleSetting s = BrandSaleSetting.create(1L, snapshot(53000, true, false, true), T0);

        assertThat(s.markMissing(T1)).isTrue();
        assertThat(s.isOnurimDeleted()).isTrue();
        assertThat(s.isSellable()).isFalse();
        assertThat(s.markMissing(T1.plusMinutes(10))).isFalse();
    }

    @Test
    void 판매금액_없이는_노출할_수_없다() {
        BrandSaleSetting s = BrandSaleSetting.create(1L, snapshot(53000, true, false, true), T0);

        assertCode(() -> s.changeSale(null, true), ShopErrorCode.SALE_SETTING_SALE_PRICE_REQUIRED);
    }

    @Test
    void 판매금액은_0보다_커야_한다() {
        BrandSaleSetting s = BrandSaleSetting.create(1L, snapshot(53000, true, false, true), T0);

        assertCode(() -> s.changeSale(0L, false), ShopErrorCode.SALE_SETTING_SALE_PRICE_INVALID);
        assertCode(() -> s.changeSale(-1L, false), ShopErrorCode.SALE_SETTING_SALE_PRICE_INVALID);
    }

    @Test
    void 판매금액을_비우면_노출도_꺼진다() {
        BrandSaleSetting s = BrandSaleSetting.create(1L, snapshot(53000, true, false, true), T0);
        s.changeSale(70000L, true);

        s.changeSale(null, false);

        assertThat(s.getSalePrice()).isNull();
        assertThat(s.isDisplayYn()).isFalse();
    }

    @Test
    void 역마진은_온우림_가격이_판매금액_이상일_때다() {
        BrandSaleSetting s = BrandSaleSetting.create(1L, snapshot(53000, true, false, true), T0);
        assertThat(s.isReverseMargin()).isFalse();

        s.changeSale(53001L, false);
        assertThat(s.isReverseMargin()).isFalse();
        s.changeSale(53000L, false);
        assertThat(s.isReverseMargin()).isTrue();
        s.changeSale(40000L, false);
        assertThat(s.isReverseMargin()).isTrue();
    }

    @Test
    void 고객_노출은_노출_판매가능_판매금액이_모두_필요하다() {
        BrandSaleSetting s = BrandSaleSetting.create(1L, snapshot(53000, true, false, true), T0);
        s.changeSale(70000L, true);
        assertThat(s.isExposedToCustomer()).isTrue();

        s.applySnapshot(snapshot(53000, false, false, true), T1);
        assertThat(s.isExposedToCustomer()).isFalse();

        s.applySnapshot(snapshot(53000, true, false, true), T1);
        s.changeSale(70000L, false);
        assertThat(s.isExposedToCustomer()).isFalse();
    }

    @Test
    void 역마진_가격으로는_노출을_켤_수_없다() {
        BrandSaleSetting s = BrandSaleSetting.create(1L, snapshot(53000, true, false, true), T0);

        assertCode(() -> s.changeSale(40000L, true), ShopErrorCode.SALE_SETTING_REVERSE_MARGIN);
        assertCode(() -> s.changeSale(53000L, true), ShopErrorCode.SALE_SETTING_REVERSE_MARGIN);
        assertThat(s.isDisplayYn()).isFalse();
        assertThat(s.getSalePrice()).isNull();
    }

    @Test
    void 노출을_끈_상태에서는_역마진_가격도_저장할_수_있다() {
        BrandSaleSetting s = BrandSaleSetting.create(1L, snapshot(53000, true, false, true), T0);

        s.changeSale(40000L, false);

        assertThat(s.getSalePrice()).isEqualTo(40000L);
        assertThat(s.isDisplayYn()).isFalse();
    }

    @Test
    void 원가보다_1원이라도_높으면_노출을_켤_수_있다() {
        BrandSaleSetting s = BrandSaleSetting.create(1L, snapshot(53000, true, false, true), T0);

        s.changeSale(53001L, true);

        assertThat(s.isExposedToCustomer()).isTrue();
    }

    @Test
    void 노출_중에_온우림_원가가_올라_역마진이_되면_고객에게_노출되지_않는다() {
        BrandSaleSetting s = BrandSaleSetting.create(1L, snapshot(53000, true, false, true), T0);
        s.changeSale(70000L, true);
        assertThat(s.isExposedToCustomer()).isTrue();

        s.applySnapshot(snapshot(70000, true, false, true), T1);

        assertThat(s.isDisplayYn()).isTrue();
        assertThat(s.isReverseMargin()).isTrue();
        assertThat(s.isExposedToCustomer()).isFalse();

        s.applySnapshot(snapshot(60000, true, false, true), T1.plusMinutes(10));
        assertThat(s.isExposedToCustomer()).isTrue();
    }

    @Test
    void 읽어온_버전은_판매설정_변경과_스냅샷_반영_후에도_그대로_유지된다() {
        BrandSaleSetting s = BrandSaleSetting.of(1L, 1L, 10L, 3L, 70000L, true, "가게A", "근조화환", "MEMORIAL", 1,
            "메모", 53000, true, false, true, true, T0, 4L);

        s.changeSale(80000L, true);
        s.applySnapshot(snapshot(60000, true, false, true), T1);
        s.markMissing(T1);

        assertThat(s.getVersion()).isEqualTo(4L);
    }

    @Test
    void 새로_만든_판매설정은_버전이_없다() {
        assertThat(BrandSaleSetting.create(1L, snapshot(53000, true, false, true), T0).getVersion()).isNull();
    }
}
