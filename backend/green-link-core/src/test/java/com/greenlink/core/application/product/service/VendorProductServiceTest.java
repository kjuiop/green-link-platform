package com.greenlink.core.application.product.service;

import com.greenlink.core.application.product.dto.ProductCommand;
import com.greenlink.core.application.product.dto.VendorProductResult;
import com.greenlink.core.domain.admin.model.Admin;
import com.greenlink.core.domain.admin.model.AdminStatus;
import com.greenlink.core.domain.admin.port.AdminRepository;
import com.greenlink.core.domain.company.model.BusinessStatus;
import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.company.model.CompanyStatus;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.company.port.CompanyRepository;
import com.greenlink.core.domain.product.model.BaseProduct;
import com.greenlink.core.domain.product.model.ProductCategory;
import com.greenlink.core.domain.product.model.ProductCategoryFilter;
import com.greenlink.core.domain.product.model.Product;
import com.greenlink.core.domain.product.port.BaseProductRepository;
import com.greenlink.core.domain.product.port.ProductRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.product.ProductErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class VendorProductServiceTest {

    @Mock ProductRepository productRepository;
    @Mock BaseProductRepository baseProductRepository;
    @Mock AdminRepository adminRepository;
    @Mock CompanyRepository companyRepository;
    @InjectMocks VendorProductService service;

    private Product own(Long id, Long companyId) {
        return Product.of(id, companyId, null, "자체상품", 30000, null, null, 0, true, ProductCategory.MEMORIAL, false, null);
    }

    private Product copy(Long id, Long companyId, Long baseId) {
        return Product.of(id, companyId, baseId, "기본상품", 50000, null, null, 0, true, ProductCategory.MEMORIAL, false, null);
    }

    @Test
    void 자체_상품을_등록하면_해당_회사_소속이다() {
        given(productRepository.save(any(Product.class))).willAnswer(inv -> inv.getArgument(0));

        VendorProductResult result = service.createProduct(10L, new ProductCommand("자체상품", 30000, null, 0, ProductCategory.MEMORIAL));

        assertThat(result.baseProductId()).isNull();
        assertThat(result.enabled()).isTrue();
        verify(productRepository).save(any(Product.class));
    }

    @Test
    void 다른_수주사_상품_수정은_404다() {
        given(productRepository.findByIdAndCompanyId(1L, 10L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateProduct(10L, 1L, new ProductCommand("x", 1, null, 0, ProductCategory.MEMORIAL)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ProductErrorCode.PRODUCT_NOT_FOUND));
    }

    @Test
    void 기본_상품_복사본은_수정_삭제가_거부된다() {
        given(productRepository.findByIdAndCompanyId(1L, 10L)).willReturn(Optional.of(copy(1L, 10L, 5L)));

        assertThatThrownBy(() -> service.updateProduct(10L, 1L, new ProductCommand("x", 1, null, 0, ProductCategory.MEMORIAL)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ProductErrorCode.PRODUCT_BASE_COPY_READONLY));
        assertThatThrownBy(() -> service.deleteProduct(10L, 1L))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ProductErrorCode.PRODUCT_BASE_COPY_READONLY));
        verify(productRepository, never()).save(any());
    }

    @Test
    void 자체_상품은_삭제할_수_있다() {
        given(productRepository.findByIdAndCompanyId(2L, 10L)).willReturn(Optional.of(own(2L, 10L)));

        service.deleteProduct(10L, 2L);

        ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
        verify(productRepository).save(captor.capture());
        assertThat(captor.getValue().isDeleted()).isTrue();
        assertThat(captor.getValue().getDeletedAt()).isNotNull();
    }

    @Test
    void 기본_상품_복사본의_가격과_ON_OFF를_바꾸면_기본_가격도_함께_내려준다() {
        given(productRepository.findByIdAndCompanyId(1L, 10L)).willReturn(Optional.of(copy(1L, 10L, 5L)));
        given(productRepository.save(any(Product.class))).willAnswer(inv -> inv.getArgument(0));
        given(baseProductRepository.findById(5L))
                .willReturn(Optional.of(BaseProduct.of(5L, "기본상품", 50000, null, null, 0, ProductCategory.MEMORIAL, false, null)));

        VendorProductResult result = service.changeSetting(10L, 1L, 42000, false);

        assertThat(result.price()).isEqualTo(42000);
        assertThat(result.enabled()).isFalse();
        assertThat(result.basePrice()).isEqualTo(50000);
    }

    @Test
    void 음수_가격_설정은_거부된다() {
        given(productRepository.findByIdAndCompanyId(1L, 10L)).willReturn(Optional.of(own(1L, 10L)));

        assertThatThrownBy(() -> service.changeSetting(10L, 1L, -1, true))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 관리_목록은_OFF_상품도_포함하고_기본_가격을_채운다() {
        PageRequest pageable = PageRequest.of(0, 20);
        given(productRepository.search(10L, null, null, false, pageable))
                .willReturn(new PageImpl<>(List.of(copy(1L, 10L, 5L), own(2L, 10L)), pageable, 2));
        given(baseProductRepository.findAllByIdIn(any()))
                .willReturn(List.of(BaseProduct.of(5L, "기본상품", 55000, null, null, 0, ProductCategory.MEMORIAL, false, null)));

        var page = service.getProducts(10L, null, pageable);

        assertThat(page.content()).extracting(VendorProductResult::basePrice).containsExactly(55000L, null);
    }

    @Test
    void 관리_목록은_종류_조건을_저장소에_넘긴다() {
        PageRequest pageable = PageRequest.of(0, 20);
        ProductCategoryFilter filter = ProductCategoryFilter.parse("NONE");
        given(productRepository.search(10L, "화환", filter, false, pageable))
                .willReturn(new PageImpl<>(List.of(own(2L, 10L)), pageable, 1));

        var page = service.getProducts(10L, "화환", filter, pageable);

        assertThat(page.content()).hasSize(1);
        verify(productRepository).search(10L, "화환", filter, false, pageable);
    }

    @Test
    void 발주용_검색은_수주사_계정의_회사_기준_ON_상품만_조회한다() {
        PageRequest pageable = PageRequest.of(0, 20);
        given(adminRepository.findById(7L)).willReturn(Optional.of(
                Admin.of(7L, "v", "pw", "홍", "010", null, 10L, AdminStatus.ACTIVE, "2026-10-22T10:00:00", null)));
        given(companyRepository.findById(10L)).willReturn(Optional.of(
                Company.of(10L, "000-00-00010", "수주사", null, "02-000-0010", null, null, null,
                        CompanyType.VENDOR, CompanyStatus.ACTIVE, true, null, null, null, null, null,
                        BusinessStatus.OPEN, 2000L)));
        given(productRepository.search(10L, "화환", true, pageable))
                .willReturn(new PageImpl<>(List.of(own(2L, 10L)), pageable, 1));

        var page = service.searchAvailable(7L, "화환", pageable);

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).price()).isEqualTo(32000L);
        verify(productRepository).search(10L, "화환", true, pageable);
    }

    @Test
    void 존재하지_않는_수주사로_검색하면_404다() {
        given(adminRepository.findById(7L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.searchAvailable(7L, null, PageRequest.of(0, 20)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 관리_목록의_가격대는_발주_화면_가격_기준이고_복사본_크기는_기본상품을_따른다() {
        PageRequest pageable = PageRequest.of(0, 20);
        given(companyRepository.findById(10L)).willReturn(Optional.of(
                Company.of(10L, "000-00-00010", "수주사", null, "02-000-0010", null, null, null,
                        CompanyType.VENDOR, CompanyStatus.ACTIVE, true, null, null, null, null, null,
                        BusinessStatus.OPEN, 3000L)));
        Product wreath = Product.of(1L, 10L, null, "근조", 37_000, null, null, 0, true, ProductCategory.MEMORIAL, false, null);
        Product plantCopy = Product.of(2L, 10L, 5L, "고무나무", 90_000, null, null, 0, true, ProductCategory.INDOOR, false, null);
        Product plantOwn = Product.of(3L, 10L, null, "몬스테라", 70_000, null, null, 0, true, ProductCategory.INDOOR, false, null)
                .withSizeClass(com.greenlink.core.domain.product.model.ProductSize.SMALL);
        Product bonsai = Product.of(4L, 10L, null, "소나무", 98_000, null, null, 0, true, ProductCategory.BONSAI, false, null);
        given(productRepository.search(10L, null, null, false, pageable))
                .willReturn(new PageImpl<>(List.of(wreath, plantCopy, plantOwn, bonsai), pageable, 4));
        given(baseProductRepository.findAllByIdIn(any())).willReturn(List.of(
                BaseProduct.of(5L, "고무나무", 90_000, null, null, 0, ProductCategory.INDOOR, false, null)
                        .withSizeClass(com.greenlink.core.domain.product.model.ProductSize.MEDIUM)));

        var rows = service.getProducts(10L, null, pageable).content();

        // 37,000 + 수수료 3,000 = 40,000 → 4만원대
        assertThat(rows).extracting(VendorProductResult::priceBand).containsExactly("W4", null, null, null);
        assertThat(rows).extracting(VendorProductResult::sizeClass).containsExactly(null, "MEDIUM", "SMALL", null);
        // 98,000 + 3,000 = 101,000 → 20만원 이하
        assertThat(rows).extracting(VendorProductResult::priceCeiling).containsExactly(null, null, null, 200_000L);
    }

    @Test
    void 자체_관엽_상품은_등록할_때_크기_분류를_저장한다() {
        given(productRepository.save(any(Product.class))).willAnswer(inv -> inv.getArgument(0));

        VendorProductResult result = service.createProduct(10L, new ProductCommand("몬스테라", 70_000, null, 0,
                ProductCategory.INDOOR, com.greenlink.core.domain.product.model.ProductSize.SMALL));

        assertThat(result.sizeClass()).isEqualTo("SMALL");
    }
}
