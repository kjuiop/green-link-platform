package com.greenlink.shopcore.application.brand.service;

import com.greenlink.shopcore.application.access.dto.AdminAccessState;
import com.greenlink.shopcore.application.access.usecase.AdminAccessStateQuery;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.domain.auth.ShopAccessPolicy;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@Transactional(readOnly = true)
public class BrandAccessService implements BrandAccessUseCase {

    private final ShopBrandRepository brandRepository;
    private final AdminAccessStateQuery accessState;

    public BrandAccessService(ShopBrandRepository brandRepository, AdminAccessStateQuery accessState) {
        this.brandRepository = brandRepository;
        this.accessState = accessState;
    }

    /**
     * 브랜드 데이터 접근 확인. 슈퍼가 아니면 토큰 값이 아니라 DB 기준 현재 상태(승인·역할·회사·배정 브랜드)로 판단한다(#1066)
     * — 정지·역할/회사 변경·배정 해제가 다음 요청부터 반영된다.
     */
    @Override
    public void requireAccess(Long adminId, ShopRole role, Long companyId, Long brandId) {
        ShopBrand brand = brandRepository.findById(brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));
        if (role == ShopRole.SUPER_ADMIN) {
            return;
        }
        AdminAccessState state = accessState.current(adminId)
            .filter(AdminAccessState::active)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED));
        if (!ShopAccessPolicy.canAccessBrand(state.role(), state.companyId(), state.brandIds(), brand)) {
            throw new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED);
        }
    }
}
