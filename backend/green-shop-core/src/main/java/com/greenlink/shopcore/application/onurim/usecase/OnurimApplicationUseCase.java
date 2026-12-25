package com.greenlink.shopcore.application.onurim.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationDetail;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationPage;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationStatus;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationView;
import com.greenlink.shopcore.application.onurim.dto.OnurimCompanyType;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplyCommand;
import com.greenlink.shopcore.application.onurim.dto.OnurimDocumentRequirement;

import java.util.Optional;

public interface OnurimApplicationUseCase {

    OnurimApplicationView apply(ManagementActor actor, OnurimApplyCommand command);

    Optional<OnurimApplicationView> getLatest(ManagementActor actor);

    OnurimDocumentRequirement getDocumentRequirement(ManagementActor actor);

    // #1157 슈퍼관리자 전용 — 파트너·브랜드관리자는 ACCESS_MANAGE_FORBIDDEN
    OnurimApplicationPage listForReview(ManagementActor actor, OnurimApplicationStatus status, int page, int size);

    OnurimApplicationDetail getForReview(ManagementActor actor, Long id);

    OnurimApplicationDetail approve(ManagementActor actor, Long id, OnurimCompanyType type);

    OnurimApplicationDetail reject(ManagementActor actor, Long id, String reason);
}
