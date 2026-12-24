package com.greenlink.shopcore.application.brand;

import com.greenlink.shopcore.application.access.dto.AdminAccessState;
import com.greenlink.shopcore.application.access.usecase.AdminAccessStateQuery;
import com.greenlink.shopcore.application.brand.service.BrandAccessService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.member.model.ShopAdminStatus;
import com.greenlink.shopcore.global.exception.ErrorCode;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

/** 브랜드 접근은 토큰이 아니라 DB 기준 현재 상태로 판단한다(#1066). */
@ExtendWith(MockitoExtension.class)
class BrandAccessServiceTest {

    @Mock ShopBrandRepository brandRepository;
    @Mock AdminAccessStateQuery accessState;

    private BrandAccessService service;

    @BeforeEach
    void setUp() {
        service = new BrandAccessService(brandRepository, accessState);
        org.mockito.Mockito.lenient().when(brandRepository.findById(100L))
            .thenReturn(Optional.of(ShopBrand.of(100L, 7L, "브랜드", null)));
    }

    private void assertCode(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }

    private void state(ShopRole role, Long companyId, ShopAdminStatus status, Set<Long> brandIds) {
        given(accessState.current(10L)).willReturn(Optional.of(new AdminAccessState(5L, role, companyId, status, brandIds)));
    }

    @Test
    void 없는_브랜드는_BRAND_NOT_FOUND() {
        assertCode(() -> service.requireAccess(10L, ShopRole.SUPER_ADMIN, null, 999L), ShopErrorCode.BRAND_NOT_FOUND);
    }

    @Test
    void 슈퍼관리자는_상태_조회_없이_통과한다() {
        assertThatCode(() -> service.requireAccess(1L, ShopRole.SUPER_ADMIN, null, 100L)).doesNotThrowAnyException();
        verifyNoInteractions(accessState);
    }

    @Test
    void 파트너는_자기_회사_브랜드에_접근한다() {
        state(ShopRole.PARTNER_ADMIN, 7L, ShopAdminStatus.APPROVED, Set.of());
        assertThatCode(() -> service.requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 100L)).doesNotThrowAnyException();
    }

    @Test
    void 파트너가_다른_회사_브랜드에_접근하면_거부된다() {
        state(ShopRole.PARTNER_ADMIN, 8L, ShopAdminStatus.APPROVED, Set.of());
        assertCode(() -> service.requireAccess(10L, ShopRole.PARTNER_ADMIN, 8L, 100L), ShopErrorCode.BRAND_ACCESS_DENIED);
    }

    @Test
    void 브랜드관리자는_배정된_브랜드만() {
        state(ShopRole.BRAND_ADMIN, 7L, ShopAdminStatus.APPROVED, Set.of(100L));
        assertThatCode(() -> service.requireAccess(10L, ShopRole.BRAND_ADMIN, 7L, 100L)).doesNotThrowAnyException();
    }

    @Test
    void 브랜드관리자가_배정되지_않은_브랜드에_접근하면_거부된다() {
        state(ShopRole.BRAND_ADMIN, 7L, ShopAdminStatus.APPROVED, Set.of(101L));
        assertCode(() -> service.requireAccess(10L, ShopRole.BRAND_ADMIN, 7L, 100L), ShopErrorCode.BRAND_ACCESS_DENIED);
    }

    @Test
    void 정지된_관리자는_토큰이_파트너여도_거부된다() {
        state(ShopRole.PARTNER_ADMIN, 7L, ShopAdminStatus.SUSPENDED, Set.of());
        assertCode(() -> service.requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 100L), ShopErrorCode.BRAND_ACCESS_DENIED);
    }

    @Test
    void 토큰은_파트너지만_DB에서_브랜드관리자로_바뀌면_배정_브랜드만() {
        state(ShopRole.BRAND_ADMIN, 7L, ShopAdminStatus.APPROVED, Set.of(101L));
        assertCode(() -> service.requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 100L), ShopErrorCode.BRAND_ACCESS_DENIED);
    }

    @Test
    void 토큰_회사가_같아도_DB에서_다른_회사면_거부된다() {
        state(ShopRole.PARTNER_ADMIN, 8L, ShopAdminStatus.APPROVED, Set.of());
        assertCode(() -> service.requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 100L), ShopErrorCode.BRAND_ACCESS_DENIED);
    }

    @Test
    void 관리자_행이_없으면_거부된다() {
        given(accessState.current(10L)).willReturn(Optional.empty());
        assertCode(() -> service.requireAccess(10L, ShopRole.BRAND_ADMIN, 7L, 100L), ShopErrorCode.BRAND_ACCESS_DENIED);
    }
}
