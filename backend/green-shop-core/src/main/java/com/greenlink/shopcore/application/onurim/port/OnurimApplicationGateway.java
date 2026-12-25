package com.greenlink.shopcore.application.onurim.port;

import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationDetail;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationPage;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationStatus;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationView;
import com.greenlink.shopcore.application.onurim.dto.OnurimCompanyType;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplyCommand;
import com.greenlink.shopcore.application.onurim.dto.OnurimDocumentRequirement;

import java.util.Optional;

public interface OnurimApplicationGateway {

    OnurimApplicationView apply(Long adminId, Long companyId, OnurimApplyCommand command);

    Optional<OnurimApplicationView> findLatest(Long companyId);

    OnurimDocumentRequirement getDocumentRequirement(Long adminId, Long companyId);

    // #1157 슈퍼관리자 심사 — operatorId 는 슈퍼관리자의 온우림 관리자 id(온우림에서 다시 확인)
    OnurimApplicationPage listForReview(Long operatorId, OnurimApplicationStatus status, int page, int size);

    OnurimApplicationDetail getForReview(Long operatorId, Long id);

    OnurimApplicationDetail approve(Long operatorId, Long id, OnurimCompanyType type);

    OnurimApplicationDetail reject(Long operatorId, Long id, String reason);
}
