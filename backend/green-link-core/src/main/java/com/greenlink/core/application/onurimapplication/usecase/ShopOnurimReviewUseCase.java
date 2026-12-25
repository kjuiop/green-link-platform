package com.greenlink.core.application.onurimapplication.usecase;

import com.greenlink.core.application.onurimapplication.dto.OnurimApplicationResult;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.onurimapplication.model.OnurimApplicationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * shop-admin 슈퍼관리자가 온우림 이용 신청을 보고 승인·반려한다(#1157, shop 내부 호출).
 * 처리자(operatorId)는 shop 슈퍼관리자의 온우림 관리자 id — 매번 온우림 슈퍼관리자인지 다시 확인한다.
 */
public interface ShopOnurimReviewUseCase {
    Page<OnurimApplicationResult> list(Long operatorId, OnurimApplicationStatus status, Pageable pageable);
    OnurimApplicationResult get(Long operatorId, Long id);
    OnurimApplicationResult approve(Long operatorId, Long id, CompanyType type);
    OnurimApplicationResult reject(Long operatorId, Long id, String reason);
}
