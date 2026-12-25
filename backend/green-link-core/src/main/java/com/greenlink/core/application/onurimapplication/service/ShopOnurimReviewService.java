package com.greenlink.core.application.onurimapplication.service;

import com.greenlink.core.application.onurimapplication.dto.OnurimApplicationResult;
import com.greenlink.core.application.onurimapplication.usecase.ManageOnurimApplicationUseCase;
import com.greenlink.core.application.onurimapplication.usecase.ShopOnurimReviewUseCase;
import com.greenlink.core.domain.admin.model.Admin;
import com.greenlink.core.domain.admin.model.AdminStatus;
import com.greenlink.core.domain.admin.port.AdminRepository;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.onurimapplication.model.OnurimApplicationStatus;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.auth.AuthErrorCode;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 승인·반려 로직은 온우림 관리자 화면과 같은 {@link ManageOnurimApplicationUseCase} 를 그대로 쓴다 —
 * 다른 빈 호출이라 그쪽 @Transactional 이 이 트랜잭션에 참여한다.
 */
@Service
public class ShopOnurimReviewService implements ShopOnurimReviewUseCase {

    private final ManageOnurimApplicationUseCase manage;
    private final AdminRepository adminRepository;

    public ShopOnurimReviewService(ManageOnurimApplicationUseCase manage, AdminRepository adminRepository) {
        this.manage = manage;
        this.adminRepository = adminRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OnurimApplicationResult> list(Long operatorId, OnurimApplicationStatus status, Pageable pageable) {
        requireSuperAdmin(operatorId);
        return manage.list(status, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public OnurimApplicationResult get(Long operatorId, Long id) {
        requireSuperAdmin(operatorId);
        return manage.get(id);
    }

    @Override
    @Transactional
    public OnurimApplicationResult approve(Long operatorId, Long id, CompanyType type) {
        requireSuperAdmin(operatorId);
        return manage.approve(id, type, operatorId);
    }

    @Override
    @Transactional
    public OnurimApplicationResult reject(Long operatorId, Long id, String reason) {
        requireSuperAdmin(operatorId);
        return manage.reject(id, reason, operatorId);
    }

    private void requireSuperAdmin(Long operatorId) {
        boolean ok = operatorId != null && adminRepository.findById(operatorId)
            .filter(a -> !a.isDeleted() && a.getStatus() == AdminStatus.ACTIVE)
            .filter(Admin::isSuperAdmin)
            .isPresent();
        if (!ok) {
            throw new BusinessException(AuthErrorCode.SHOP_REVIEW_OPERATOR_FORBIDDEN);
        }
    }
}
