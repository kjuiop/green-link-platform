package com.greenlink.shopcore.application.admin;

import com.greenlink.shopcore.application.admin.dto.CompanyOverview;
import com.greenlink.shopcore.application.admin.dto.ShopAdminView;
import com.greenlink.shopcore.application.admin.service.CompanyOverviewService;
import com.greenlink.shopcore.application.admin.usecase.ShopAdminManagementUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.member.model.ShopAdminStatus;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class CompanyOverviewServiceTest {

    private static final ManagementActor SUPER = new ManagementActor(99L, null, ShopRole.SUPER_ADMIN);

    @Mock ShopAdminManagementUseCase managementUseCase;
    @Mock ShopBrandRepository brandRepository;

    private ShopAdminView view(Long companyId, String companyName, String name, String loginId,
                               ShopAdminStatus status, ShopRole role, boolean companyOnurim) {
        return new ShopAdminView(null, null, companyId, loginId, name, companyName, role, null, status,
            null, null, null, Set.of(), Set.of(), false, false, companyOnurim);
    }

    @Test
    void 슈퍼관리자가_아니면_거부되고_조회하지_않는다() {
        CompanyOverviewService service = new CompanyOverviewService(managementUseCase, brandRepository);

        assertThatThrownBy(() -> service.list(new ManagementActor(50L, 7L, ShopRole.PARTNER_ADMIN)))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ACCESS_MANAGE_FORBIDDEN));
        verifyNoInteractions(managementUseCase, brandRepository);
    }

    @Test
    void 회사별로_멤버_수와_브랜드_수와_파트너를_집계하고_이름순으로_정렬한다() {
        given(managementUseCase.list(SUPER, null, null)).willReturn(List.of(
            view(8L, "나회사", "김나", "na", ShopAdminStatus.APPROVED, ShopRole.PARTNER_ADMIN, false),
            view(7L, "가회사", "이가", "ga", ShopAdminStatus.APPROVED, ShopRole.PARTNER_ADMIN, true),
            view(7L, "가회사", "박브", "br", ShopAdminStatus.APPROVED, ShopRole.BRAND_ADMIN, true),
            view(7L, "가회사", "최대", "wait", ShopAdminStatus.PENDING, null, true),
            view(7L, "가회사", "정중", "stop", ShopAdminStatus.SUSPENDED, ShopRole.BRAND_ADMIN, true)));
        given(brandRepository.findAll()).willReturn(List.of(
            ShopBrand.of(1L, 7L, "b1", null), ShopBrand.of(2L, 7L, "b2", null)));

        List<CompanyOverview> result = new CompanyOverviewService(managementUseCase, brandRepository).list(SUPER);

        assertThat(result).extracting(CompanyOverview::companyName).containsExactly("가회사", "나회사");
        CompanyOverview first = result.get(0);
        assertThat(first.approvedCount()).isEqualTo(2);
        assertThat(first.pendingCount()).isEqualTo(1);
        assertThat(first.suspendedCount()).isEqualTo(1);
        assertThat(first.brandCount()).isEqualTo(2);
        assertThat(first.onurimEnabled()).isTrue();
        assertThat(first.partnerAdmins()).extracting(CompanyOverview.PartnerAdmin::loginId).containsExactly("ga");
        assertThat(result.get(1).brandCount()).isZero();
        assertThat(result.get(1).onurimEnabled()).isFalse();
    }
}
