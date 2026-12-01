package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.shopservice.dto.ShopProductResult;
import com.greenlink.core.application.shopservice.dto.ShopVendorResult;
import com.greenlink.core.domain.company.model.BusinessStatus;
import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.company.model.CompanyRegion;
import com.greenlink.core.domain.company.model.CompanyStatus;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.product.model.Product;
import com.greenlink.core.domain.product.model.ProductCategory;
import com.greenlink.core.domain.product.port.ProductRepository;
import com.greenlink.core.domain.product.port.ProductRepository.VendorMatch;
import com.greenlink.core.global.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class ShopCatalogServiceTest {

    @Mock ProductRepository productRepository;
    @Mock ShopVendorResolver vendorResolver;
    @InjectMocks ShopCatalogService service;

    private Company vendor(Long id, String name, long fee) {
        return Company.of(id, null, name, "대표", "02-0000-0000", null, "서울", "", CompanyType.VENDOR,
                CompanyStatus.ACTIVE, true, null, null, null, null, null, BusinessStatus.OPEN, fee);
    }

    private ShopVendorResolver.Vendor available(Company c, String sido, String sigungu) {
        return new ShopVendorResolver.Vendor(c, 100L + c.getId(), List.of(new CompanyRegion(1L, c.getId(), sido, sigungu)));
    }

    @Test
    void 수주사_목록의_최저가는_상품가에_수수료를_더한_값이다() {
        given(productRepository.findVendorMatches(null, null, null))
                .willReturn(List.of(new VendorMatch(1L, 3, 40000), new VendorMatch(2L, 1, 30000)));
        given(vendorResolver.findAvailable(anyCollection())).willReturn(List.of(
                available(vendor(1L, "가게A", 3000), "서울특별시", "전체"),
                available(vendor(2L, "가게B", 2000), "서울특별시", "강남구")));

        List<ShopVendorResult> result = service.getVendors("서울특별시", "강남구");

        assertThat(result).extracting(ShopVendorResult::companyId).containsExactly(2L, 1L);
        assertThat(result).extracting(ShopVendorResult::minPrice).containsExactly(32000L, 43000L);
        assertThat(result).extracting(ShopVendorResult::productCount).containsExactly(1L, 3L);
    }

    @Test
    void 요청_지역을_서비스하지_않는_수주사는_목록에서_빠진다() {
        given(productRepository.findVendorMatches(null, null, null)).willReturn(List.of(new VendorMatch(1L, 3, 40000)));
        given(vendorResolver.findAvailable(anyCollection()))
                .willReturn(List.of(available(vendor(1L, "가게A", 3000), "부산광역시", "전체")));

        assertThat(service.getVendors("서울특별시", "강남구")).isEmpty();
    }

    @Test
    void 활성_상품이_없으면_빈_목록이다() {
        given(productRepository.findVendorMatches(null, null, null)).willReturn(List.of());

        assertThat(service.getVendors(null, null)).isEmpty();
    }

    @Test
    void 상품_목록은_가격에_수수료가_더해지고_내부_정보는_노출하지_않는다() {
        given(vendorResolver.findAvailable(List.of(1L)))
                .willReturn(List.of(available(vendor(1L, "가게A", 3000), "서울특별시", "전체")));
        given(productRepository.findAllEnabledByCompanyId(1L)).willReturn(List.of(
                Product.of(10L, 1L, 5L, "근조화환", 50000, "메모", null, 2, true, ProductCategory.MEMORIAL, false, null),
                Product.of(11L, 1L, null, "분류없음", 20000, null, null, 1, true, null, false, null)));

        List<ShopProductResult> result = service.getProducts(1L);

        assertThat(result).extracting(ShopProductResult::price).containsExactly(53000L, 23000L);
        assertThat(result.get(0).category()).isEqualTo("MEMORIAL");
        assertThat(result.get(0).memo()).isEqualTo("메모");
        assertThat(result.get(1).category()).isNull();
    }

    @Test
    void 주문_불가_수주사의_상품은_조회할_수_없다() {
        given(vendorResolver.findAvailable(List.of(1L))).willReturn(List.of());

        assertThatThrownBy(() -> service.getProducts(1L)).isInstanceOf(BusinessException.class);
    }
}
