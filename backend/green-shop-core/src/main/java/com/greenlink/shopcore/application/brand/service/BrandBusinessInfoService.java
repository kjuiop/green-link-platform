package com.greenlink.shopcore.application.brand.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.brand.dto.BusinessInfoCommand;
import com.greenlink.shopcore.application.brand.usecase.BrandBusinessInfoUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.common.ManagementGuard;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.BrandBusinessInfoRepository;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/** 브랜드 사업체 정보(#1121). 브랜드를 관리할 수 있는 슈퍼·파트너만 */
@Service
public class BrandBusinessInfoService implements BrandBusinessInfoUseCase {

    private final BrandBusinessInfoRepository repository;
    private final ShopBrandRepository brandRepository;
    private final ManagementGuard guard;
    private final AuditRecorder audit;
    private final Clock clock;

    public BrandBusinessInfoService(BrandBusinessInfoRepository repository, ShopBrandRepository brandRepository,
                                    ManagementGuard guard, AuditRecorder audit, Clock clock) {
        this.repository = repository;
        this.brandRepository = brandRepository;
        this.guard = guard;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public BrandBusinessInfo get(ManagementActor actor, Long brandId) {
        requireManage(actor, brandId);
        return repository.findByBrandId(brandId).orElseGet(() -> BrandBusinessInfo.empty(brandId));
    }

    @Override
    @Transactional
    public BrandBusinessInfo update(ManagementActor actor, Long brandId, BusinessInfoCommand c) {
        ShopBrand brand = requireManage(actor, brandId);
        if (c == null) {
            throw new ShopBusinessException(ShopErrorCode.BRAND_BUSINESS_INFO_INVALID);
        }
        BrandBusinessInfo saved = repository.save(BrandBusinessInfo.of(brandId, c.businessName(), c.ownerName(),
            c.bizNo(), c.address(), c.phone(), c.bankName(), c.bankAccount(), c.accountHolder(),
            LocalDateTime.now(clock)));
        audit.record(AuditEntry.of(AuditAction.BRAND_BUSINESS_INFO_UPDATE, brand.getCompanyId(), brandId, "BRAND",
            brandId, saved.businessName() == null ? "(상호 없음)" : saved.businessName()));
        return saved;
    }

    private ShopBrand requireManage(ManagementActor actor, Long brandId) {
        ShopBrand brand = brandRepository.findById(brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));
        guard.requireCanManage(actor, brand.getCompanyId());
        return brand;
    }
}
