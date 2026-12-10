package com.greenlink.shopcore.application.order;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.dto.IntakeCustomerOption;
import com.greenlink.shopcore.application.order.dto.IntakeProductOption;
import com.greenlink.shopcore.application.order.service.ShopOrderIntakeLookupService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerPage;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ShopOrderIntakeLookupServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 15, 0);
    private static final ManagementActor BRAND_ADMIN = new ManagementActor(11L, 7L, ShopRole.BRAND_ADMIN);

    @Mock BrandAccessUseCase brandAccess;
    @Mock ShopCustomerRepository customerRepository;
    @Mock BrandSaleSettingRepository saleSettingRepository;
    ShopOrderIntakeLookupService service;

    @BeforeEach
    void setUp() {
        service = new ShopOrderIntakeLookupService(brandAccess, customerRepository, saleSettingRepository);
    }

    private static BrandSaleSetting setting(long id, String name, String category, String vendor, boolean displayed,
                                            boolean enabled, boolean deleted) {
        return BrandSaleSetting.of(id, 1L, 100 + id, 4L, 70000L, displayed, vendor, name, category, 0, null, 53000,
            enabled, deleted, true, true, NOW);
    }

    @Test
    void 고객은_두_글자부터_이름_전화로_찾고_필요한_값만_준다() {
        ShopCustomer c = ShopCustomer.restore(5L, 1L, 7L, "01012345678", "한빛건설", com.greenlink.shopcore.domain.customer.model.ShopCustomerType.GUEST, null, null, null, null, NOW, NOW);
        given(customerRepository.search(1L, "1234", null, null, 0, 10)).willReturn(new ShopCustomerPage(List.of(c), 1, 0, 10));

        List<IntakeCustomerOption> found = service.customers(BRAND_ADMIN, 1L, " 1234 ");

        assertThat(found).containsExactly(new IntakeCustomerOption(5L, "한빛건설", "01012345678", "GUEST", NOW, "PERSONAL", null));
        verify(brandAccess).requireAccess(11L, ShopRole.BRAND_ADMIN, 7L, 1L);
        assertThat(service.customers(BRAND_ADMIN, 1L, "한")).isEmpty();
        assertThat(service.customers(BRAND_ADMIN, 1L, null)).isEmpty();
    }

    @Test
    void 상품은_삭제_비활성을_빼고_숨긴_상품도_주되_노출_상품이_먼저다() {
        given(saleSettingRepository.findAllByBrandId(1L)).willReturn(List.of(
            setting(1, "근조 3단", "근조화환", "가게A", false, true, false),
            setting(2, "근조 대품", "근조화환", "가게B", true, true, false),
            setting(3, "근조 삭제", "근조화환", "가게A", true, true, true),
            setting(4, "근조 비활성", "근조화환", "가게A", true, false, false),
            setting(5, "축하 3단", "축하화환", "가게A", true, true, false)));

        List<IntakeProductOption> all = service.products(BRAND_ADMIN, 1L, "근조");

        assertThat(all).extracting(IntakeProductOption::saleSettingId).containsExactly(2L, 1L);
        assertThat(all.get(1).displayed()).isFalse();
        assertThat(all.get(0).onurimPrice()).isEqualTo(53000);
        // 수주사 이름·분류로도 찾는다
        assertThat(service.products(BRAND_ADMIN, 1L, "가게b")).extracting(IntakeProductOption::saleSettingId).containsExactly(2L);
        assertThat(service.products(BRAND_ADMIN, 1L, "축하화환")).extracting(IntakeProductOption::saleSettingId).containsExactly(5L);
    }

    @Test
    void 상품은_최대_30개() {
        given(saleSettingRepository.findAllByBrandId(1L)).willReturn(IntStream.rangeClosed(1, 40)
            .mapToObj(i -> setting(i, "상품" + i, null, "가게", true, true, false)).toList());
        assertThat(service.products(BRAND_ADMIN, 1L, "")).hasSize(30);
    }

    @Test
    void 브랜드_권한이_없으면_조회하지_않는다() {
        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED))
            .given(brandAccess).requireAccess(11L, ShopRole.BRAND_ADMIN, 7L, 2L);

        assertThatThrownBy(() -> service.customers(BRAND_ADMIN, 2L, "한빛")).isInstanceOf(ShopBusinessException.class);
        assertThatThrownBy(() -> service.products(BRAND_ADMIN, 2L, "근조")).isInstanceOf(ShopBusinessException.class);
        verify(customerRepository, never()).search(anyLong(), any(), any(), any(), anyInt(), anyInt());
        verify(saleSettingRepository, never()).findAllByBrandId(any());
    }
}
