package com.greenlink.shopcore.application.vendor;

import com.greenlink.shopcore.application.salesetting.usecase.BrandSaleSettingQueryUseCase;
import com.greenlink.shopcore.application.vendor.dto.CustomerVendor;
import com.greenlink.shopcore.application.vendor.dto.RegionGroup;
import com.greenlink.shopcore.application.vendor.service.CustomerVendorQueryService;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.vendorregion.model.VendorRegion;
import com.greenlink.shopcore.domain.vendorregion.port.VendorRegionRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class CustomerVendorQueryServiceTest {

    @Mock BrandSaleSettingQueryUseCase productQuery;
    @Mock VendorRegionRepository regionRepository;

    private CustomerVendorQueryService service;

    @BeforeEach
    void setUp() {
        service = new CustomerVendorQueryService(productQuery, regionRepository);
    }

    private static BrandSaleSetting product(long id, long vendorId, String vendorName, long salePrice) {
        return BrandSaleSetting.of(id, 1L, id + 1000, vendorId, salePrice, true, vendorName, "상품" + id,
            "MEMORIAL", 1, "메모", 50000, true, false, true, true, LocalDateTime.of(2026, 12, 1, 10, 0));
    }

    @Test
    void 지역을_배송하는_꽃집만_최저가_순으로_돌려준다() {
        given(productQuery.listForCustomer("ai-flower")).willReturn(List.of(
            product(1, 3, "가게A", 90000), product(2, 3, "가게A", 70000),
            product(3, 4, "가게B", 60000), product(4, 5, "가게C", 50000)));
        given(regionRepository.findByVendorCompanyIdIn(Set.of(3L, 4L, 5L))).willReturn(List.of(
            new VendorRegion(3L, "서울", "구로구"), new VendorRegion(4L, "서울", "전체"), new VendorRegion(5L, "경기", "전체")));

        List<CustomerVendor> result = service.vendors("ai-flower", "서울특별시", "구로구");

        assertThat(result).extracting(CustomerVendor::name).containsExactly("가게B", "가게A");
        CustomerVendor a = result.get(1);
        assertThat(a.minPrice()).isEqualTo(70000);
        assertThat(a.products()).extracting(BrandSaleSetting::getId).containsExactly(1L, 2L);
    }

    @Test
    void 시군구가_비면_시도_전체에서_찾는다() {
        given(productQuery.listForCustomer("ai-flower")).willReturn(List.of(product(1, 3, "가게A", 90000)));
        given(regionRepository.findByVendorCompanyIdIn(any())).willReturn(List.of(new VendorRegion(3L, "세종", "전체")));

        assertThat(service.vendors("ai-flower", "세종", "세종시")).hasSize(1);
        assertThat(service.vendors("ai-flower", "세종특별자치시", null)).hasSize(1);
    }

    @Test
    void 노출_상품이_없으면_지역을_읽지_않고_빈_목록() {
        given(productQuery.listForCustomer("ai-flower")).willReturn(List.of());

        assertThat(service.vendors("ai-flower", "서울", "구로구")).isEmpty();
        assertThat(service.regions("ai-flower")).isEmpty();
        verifyNoInteractions(regionRepository);
    }

    @Test
    void 시도가_없거나_너무_길면_400() {
        assertThatThrownBy(() -> service.vendors("ai-flower", " ", "구로구"))
            .isInstanceOf(ShopBusinessException.class)
            .extracting("errorCode").isEqualTo(ShopErrorCode.VENDOR_REGION_INVALID);
        assertThatThrownBy(() -> service.vendors("ai-flower", "서울", "가".repeat(31)))
            .isInstanceOf(ShopBusinessException.class);
        verifyNoInteractions(productQuery);
    }

    @Test
    void 지역_목록은_노출_꽃집의_지역을_시도별로_모은다() {
        given(productQuery.listForCustomer("ai-flower")).willReturn(List.of(
            product(1, 3, "가게A", 90000), product(2, 4, "가게B", 60000)));
        given(regionRepository.findByVendorCompanyIdIn(Set.of(3L, 4L))).willReturn(List.of(
            new VendorRegion(3L, "서울", "종로구"), new VendorRegion(3L, "서울", "강남구"),
            new VendorRegion(4L, "서울", "강남구"), new VendorRegion(4L, "경기", "전체")));

        List<RegionGroup> result = service.regions("ai-flower");

        assertThat(result).containsExactly(
            new RegionGroup("경기", true, List.of()),
            new RegionGroup("서울", false, List.of("강남구", "종로구")));
        verify(regionRepository).findByVendorCompanyIdIn(Set.of(3L, 4L));
    }
}
