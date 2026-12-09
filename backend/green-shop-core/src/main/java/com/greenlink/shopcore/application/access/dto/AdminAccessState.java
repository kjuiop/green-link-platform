package com.greenlink.shopcore.application.access.dto;

import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.member.model.ShopAdminStatus;

import java.util.Set;

/** DB 기준 관리자 현재 상태 — 토큰 값 대신 이걸로 역할·회사·브랜드를 판단한다(#1066). */
public record AdminAccessState(Long memberId, ShopRole role, Long companyId, ShopAdminStatus status, Set<Long> brandIds) {

    public AdminAccessState {
        brandIds = brandIds == null ? Set.of() : Set.copyOf(brandIds);
    }

    /** 승인된 관리자(역할·회사 있음)만 관리 기능을 쓸 수 있다. */
    public boolean active() {
        return status == ShopAdminStatus.APPROVED && role != null && companyId != null;
    }
}
