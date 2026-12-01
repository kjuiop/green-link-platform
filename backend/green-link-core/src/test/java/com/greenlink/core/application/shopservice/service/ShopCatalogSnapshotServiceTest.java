package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.shopservice.dto.ShopCatalogProductPage;
import com.greenlink.core.application.shopservice.dto.ShopCatalogVendorResult;
import com.greenlink.core.domain.company.model.BusinessStatus;
import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.company.model.CompanyRegion;
import com.greenlink.core.domain.company.model.CompanyStatus;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.company.port.CompanyRepository;
import com.greenlink.core.domain.product.model.Product;
import com.greenlink.core.domain.product.model.ProductCategory;
import com.greenlink.core.domain.product.port.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ShopCatalogSnapshotServiceTest {

    @Mock ProductRepository productRepository;
    @Mock CompanyRepository companyRepository;
    @Mock ShopVendorResolver vendorResolver;
    @InjectMocks ShopCatalogSnapshotService service;

    private Company vendor(Long id, String name, long fee) {
        return Company.of(id, null, name, "대표", "02-0000-0000", null, "서울", "", CompanyType.VENDOR,
                CompanyStatus.ACTIVE, true, null, null, null, null, null, BusinessStatus.OPEN, fee);
    }

    private ShopVendorResolver.Vendor available(Company c) {
        return new ShopVendorResolver.Vendor(c, 100L + c.getId(), List.of());
    }

    private Product product(long id, long companyId, long price, boolean enabled, boolean deleted) {
        return Product.of(id, companyId, null, "상품" + id, price, "메모", null, 1, enabled,
                ProductCategory.MEMORIAL, deleted, deleted ? LocalDateTime.of(2026, 12, 1, 9, 0) : null);
    }

    @Test
    void 숨김_상품도_enabled_false로_포함된다() {
        Company a = vendor(1L, "가게A", 3000);
        given(productRepository.findAllOwnedIncludingDeletedAfterId(0, 200))
                .willReturn(List.of(product(10, 1L, 50000, false, false)));
        given(companyRepository.findAllByIdIn(anyList())).willReturn(List.of(a));
        given(vendorResolver.findAvailable(anyCollection())).willReturn(List.of(available(a)));

        ShopCatalogProductPage page = service.getProducts(0, 200);

        assertThat(page.items()).singleElement().satisfies(i -> {
            assertThat(i.enabled()).isFalse();
            assertThat(i.deleted()).isFalse();
        });
    }

    @Test
    void 삭제된_상품은_deleted_true로_포함된다() {
        Company a = vendor(1L, "가게A", 3000);
        given(productRepository.findAllOwnedIncludingDeletedAfterId(0, 200))
                .willReturn(List.of(product(10, 1L, 50000, true, true)));
        given(companyRepository.findAllByIdIn(anyList())).willReturn(List.of(a));
        given(vendorResolver.findAvailable(anyCollection())).willReturn(List.of(available(a)));

        assertThat(service.getProducts(0, 200).items()).singleElement()
                .satisfies(i -> assertThat(i.deleted()).isTrue());
    }

    @Test
    void 가격은_상품가에_수주사_수수료를_더한_값이다() {
        Company a = vendor(1L, "가게A", 3000);
        given(productRepository.findAllOwnedIncludingDeletedAfterId(0, 200))
                .willReturn(List.of(product(10, 1L, 50000, true, false)));
        given(companyRepository.findAllByIdIn(anyList())).willReturn(List.of(a));
        given(vendorResolver.findAvailable(anyCollection())).willReturn(List.of(available(a)));

        assertThat(service.getProducts(0, 200).items()).singleElement()
                .satisfies(i -> assertThat(i.price()).isEqualTo(53000));
    }

    @Test
    void 영업_불가_수주사의_상품은_vendorAvailable_false로_포함된다() {
        Company a = vendor(1L, "가게A", 3000);
        given(productRepository.findAllOwnedIncludingDeletedAfterId(0, 200))
                .willReturn(List.of(product(10, 1L, 50000, true, false)));
        given(companyRepository.findAllByIdIn(anyList())).willReturn(List.of(a));
        given(vendorResolver.findAvailable(anyCollection())).willReturn(List.of());

        assertThat(service.getProducts(0, 200).items()).singleElement()
                .satisfies(i -> assertThat(i.vendorAvailable()).isFalse());
    }

    @Test
    void 회사_조회가_없는_상품도_수수료_0과_vendorAvailable_false로_포함된다() {
        given(productRepository.findAllOwnedIncludingDeletedAfterId(0, 200))
                .willReturn(List.of(product(10, 9L, 50000, true, false)));
        given(companyRepository.findAllByIdIn(anyList())).willReturn(List.of());
        given(vendorResolver.findAvailable(anyCollection())).willReturn(List.of());

        assertThat(service.getProducts(0, 200).items()).singleElement().satisfies(i -> {
            assertThat(i.price()).isEqualTo(50000);
            assertThat(i.vendorAvailable()).isFalse();
        });
    }

    @Test
    void 조회_건수가_limit과_같으면_마지막_id를_다음_커서로_준다() {
        Company a = vendor(1L, "가게A", 0);
        given(productRepository.findAllOwnedIncludingDeletedAfterId(5, 2))
                .willReturn(List.of(product(6, 1L, 1000, true, false), product(7, 1L, 1000, true, false)));
        given(companyRepository.findAllByIdIn(anyList())).willReturn(List.of(a));
        given(vendorResolver.findAvailable(anyCollection())).willReturn(List.of(available(a)));

        assertThat(service.getProducts(5, 2).nextAfterId()).isEqualTo(7L);
    }

    @Test
    void 조회_건수가_limit_미만이면_다음_커서는_null이다() {
        Company a = vendor(1L, "가게A", 0);
        given(productRepository.findAllOwnedIncludingDeletedAfterId(5, 2))
                .willReturn(List.of(product(6, 1L, 1000, true, false)));
        given(companyRepository.findAllByIdIn(anyList())).willReturn(List.of(a));
        given(vendorResolver.findAvailable(anyCollection())).willReturn(List.of(available(a)));

        assertThat(service.getProducts(5, 2).nextAfterId()).isNull();
    }

    @Test
    void 결과가_없으면_빈_페이지이고_회사를_조회하지_않는다() {
        given(productRepository.findAllOwnedIncludingDeletedAfterId(0, 200)).willReturn(List.of());

        ShopCatalogProductPage page = service.getProducts(0, 200);

        assertThat(page.items()).isEmpty();
        assertThat(page.nextAfterId()).isNull();
    }

    @Test
    void size와_afterId는_허용_범위로_보정된다() {
        given(productRepository.findAllOwnedIncludingDeletedAfterId(0, 500)).willReturn(List.of());
        given(productRepository.findAllOwnedIncludingDeletedAfterId(0, 1)).willReturn(List.of());

        service.getProducts(-3, 9999);
        service.getProducts(0, 0);

        verify(productRepository).findAllOwnedIncludingDeletedAfterId(0, 500);
        verify(productRepository).findAllOwnedIncludingDeletedAfterId(0, 1);
    }

    @Test
    void 수주사_목록은_VENDOR_BOTH_전체를_available과_지역과_함께_내려준다() {
        Company a = vendor(1L, "가게A", 3000);
        Company b = vendor(2L, "가게B", 2000);
        given(companyRepository.findAllByTypeIn(List.of(CompanyType.VENDOR, CompanyType.BOTH))).willReturn(List.of(a, b));
        given(vendorResolver.findAvailable(anyCollection())).willReturn(List.of(available(a)));
        given(companyRepository.findRegionsByCompanyIdIn(anyCollection()))
                .willReturn(Map.of(1L, List.of(new CompanyRegion(1L, 1L, "서울특별시", "전체"))));

        List<ShopCatalogVendorResult> result = service.getVendors();

        assertThat(result).extracting(ShopCatalogVendorResult::companyId).containsExactly(1L, 2L);
        assertThat(result).extracting(ShopCatalogVendorResult::available).containsExactly(true, false);
        assertThat(result.get(0).regions()).containsExactly(new ShopCatalogVendorResult.Region("서울특별시", "전체"));
        assertThat(result.get(1).regions()).isEmpty();
    }
}
