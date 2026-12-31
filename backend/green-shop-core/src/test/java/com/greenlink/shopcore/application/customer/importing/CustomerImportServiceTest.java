package com.greenlink.shopcore.application.customer.importing;

import com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.customer.port.CustomerExtrasRepository;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class CustomerImportServiceTest {

    private static final ManagementActor PARTNER = new ManagementActor(9L, 7L, ShopRole.PARTNER_ADMIN);
    private static final ManagementActor BRAND = new ManagementActor(8L, 7L, ShopRole.BRAND_ADMIN);

    @Mock BrandAccessUseCase brandAccess;
    @Mock ShopBrandRepository brandRepository;
    @Mock ShopCustomerRepository customerRepository;
    @Mock CustomerExtrasRepository extrasRepository;
    @Mock CustomerImportWriter writer;
    @Mock IdentityVerifier identityVerifier;
    CustomerImportStore store;
    CustomerImportService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-31T01:00:00Z"), ZoneId.of("Asia/Seoul"));
        store = new CustomerImportStore(clock);
        service = new CustomerImportService(brandAccess, brandRepository, customerRepository, extrasRepository, store,
            writer, identityVerifier, clock);
    }

    private static RawImportRow row(int no, String mobile, String segment) {
        return new RawImportRow(no, segment == null ? Map.of(ImportField.MOBILE, mobile)
            : Map.of(ImportField.MOBILE, mobile, ImportField.SEGMENT, segment), List.of());
    }

    @Test
    void 브랜드_관리자는_가져올_수_없다() {
        assertThatThrownBy(() -> service.preview(BRAND, 1L, List.of()))
            .isInstanceOf(ShopBusinessException.class)
            .extracting(e -> ((ShopBusinessException) e).getErrorCode())
            .isEqualTo(ShopErrorCode.CUSTOMER_IMPORT_FORBIDDEN);
        verifyNoInteractions(customerRepository);
    }

    @Test
    void 미리보기는_저장하지_않고_건수와_고객구분_값을_돌려준다() {
        given(customerRepository.findAllByBrandIdAndPhoneIn(anyLong(), any())).willReturn(List.of());
        given(extrasRepository.findAll(any())).willReturn(Map.of());

        CustomerImportPreview p = service.preview(PARTNER, 1L, List.of(
            row(2, "01011112222", "기업고객"), row(3, "010-1111-2222", "기업고객"), row(4, "01033334444", "개인"),
            row(5, "없음", null)));

        assertThat(p.totalRows()).isEqualTo(4);
        assertThat(p.customers()).isEqualTo(2);
        assertThat(p.newCustomers()).isEqualTo(2);
        assertThat(p.mergedRows()).isEqualTo(1);
        assertThat(p.errorRows()).isEqualTo(1);
        assertThat(p.segmentValues()).extracting(CustomerImportPreview.SegmentValue::value)
            .containsExactly("기업고객", "개인");
        assertThat(p.segmentValues().getFirst().suggested().name()).isEqualTo("BUSINESS");
        assertThat(p.merges()).hasSize(1);
        verifyNoInteractions(writer);
    }

    @Test
    void 화원_꽃집은_기업으로_제안한다() {
        assertThat(CustomerImportService.suggest("화원")).isEqualTo(ShopCustomerSegment.BUSINESS);
        assertThat(CustomerImportService.suggest("꽃집")).isEqualTo(ShopCustomerSegment.BUSINESS);
        assertThat(CustomerImportService.suggest("고객")).isEqualTo(ShopCustomerSegment.PERSONAL);
    }

    @Test
    void 다른_관리자의_미리보기로는_확정할_수_없다() {
        CustomerImportStore.Session s = store.put(1L, 99L, List.of());
        assertThatThrownBy(() -> service.commit(PARTNER, 1L, s.token(), Map.of(), 0, 100))
            .isInstanceOf(ShopBusinessException.class)
            .extracting(e -> ((ShopBusinessException) e).getErrorCode())
            .isEqualTo(ShopErrorCode.CUSTOMER_IMPORT_EXPIRED);
    }
}
