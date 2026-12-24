package com.greenlink.shopcore.application.brand;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.brand.dto.BusinessInfoCommand;
import com.greenlink.shopcore.application.brand.service.BrandBusinessInfoService;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.common.ManagementGuard;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.BrandBusinessInfoRepository;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BrandBusinessInfoServiceTest {

    private static final ManagementActor PARTNER = new ManagementActor(10L, 7L, ShopRole.PARTNER_ADMIN);

    @Mock BrandBusinessInfoRepository repository;
    @Mock ShopBrandRepository brandRepository;
    @Mock ManagementGuard guard;
    @Mock AuditRecorder audit;

    BrandBusinessInfoService service;

    @BeforeEach
    void setUp() {
        service = new BrandBusinessInfoService(repository, brandRepository, guard, audit,
            Clock.fixed(Instant.parse("2026-12-11T00:00:00Z"), ZoneId.of("Asia/Seoul")));
        given(brandRepository.findById(1L)).willReturn(Optional.of(ShopBrand.of(1L, 7L, "샵", null)));
        given(repository.save(any())).willAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void 없으면_빈_값을_준다() {
        given(repository.findByBrandId(1L)).willReturn(Optional.empty());

        assertThat(service.get(PARTNER, 1L).isEmpty()).isTrue();
        verify(guard).requireCanManage(PARTNER, 7L);
    }

    @Test
    void 저장하면_정리된_값과_감사_로그() {
        BrandBusinessInfo saved = service.update(PARTNER, 1L,
            new BusinessInfoCommand(" 꽃집 ", "김대표", "123-45-67890", "서울", "021234567", "국민", "123", "김대표"));

        assertThat(saved.businessName()).isEqualTo("꽃집");
        assertThat(saved.bizNo()).isEqualTo("1234567890");
        assertThat(saved.updatedAt()).isNotNull();
        ArgumentCaptor<AuditEntry> e = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(e.capture());
        assertThat(e.getValue().action()).isEqualTo(AuditAction.BRAND_BUSINESS_INFO_UPDATE);
    }

    @Test
    void 다른_회사_브랜드는_조회_수정_불가() {
        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND)).given(guard).requireCanManage(PARTNER, 7L);

        assertThatThrownBy(() -> service.update(PARTNER, 1L,
            new BusinessInfoCommand("꽃집", null, null, null, null, null, null, null)))
            .isInstanceOf(ShopBusinessException.class);
        assertThatThrownBy(() -> service.get(PARTNER, 1L)).isInstanceOf(ShopBusinessException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void 없는_브랜드는_404() {
        given(brandRepository.findById(2L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(PARTNER, 2L)).isInstanceOf(ShopBusinessException.class)
            .satisfies(e -> assertThat(((ShopBusinessException) e).getErrorCode()).isEqualTo(ShopErrorCode.BRAND_NOT_FOUND));
    }
}
