package com.greenlink.shopcore.application.onurim.service;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.common.ManagementGuard;
import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationDetail;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationPage;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationStatus;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationView;
import com.greenlink.shopcore.application.onurim.dto.OnurimCompanyType;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplyCommand;
import com.greenlink.shopcore.application.onurim.dto.OnurimDocumentRequirement;
import com.greenlink.shopcore.application.onurim.port.OnurimApplicationGateway;
import com.greenlink.shopcore.application.onurim.usecase.OnurimApplicationUseCase;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;

import java.util.Optional;

// 온우림 호출이 트랜잭션 안에 갇히지 않도록 @Transactional을 두지 않는다.
@Service
public class OnurimApplicationService implements OnurimApplicationUseCase {

    private static final int REJECT_REASON_MAX = 500;
    private static final int PAGE_SIZE_MAX = 100;

    private final OnurimApplicationGateway gateway;
    private final ManagementGuard guard;
    private final AuditRecorder audit;

    public OnurimApplicationService(OnurimApplicationGateway gateway, ManagementGuard guard, AuditRecorder audit) {
        this.gateway = gateway;
        this.guard = guard;
        this.audit = audit;
    }

    @Override
    public OnurimApplicationView apply(ManagementActor actor, OnurimApplyCommand command) {
        Long companyId = requirePartnerCompany(actor);
        return gateway.apply(actor.adminId(), companyId, command);
    }

    @Override
    public Optional<OnurimApplicationView> getLatest(ManagementActor actor) {
        return gateway.findLatest(requirePartnerCompany(actor));
    }

    @Override
    public OnurimDocumentRequirement getDocumentRequirement(ManagementActor actor) {
        return gateway.getDocumentRequirement(actor.adminId(), requirePartnerCompany(actor));
    }

    @Override
    public OnurimApplicationPage listForReview(ManagementActor actor, OnurimApplicationStatus status, int page, int size) {
        requireSuper(actor);
        OnurimApplicationStatus s = status == null ? OnurimApplicationStatus.PENDING : status;
        return gateway.listForReview(actor.adminId(), s, Math.max(page, 0), Math.min(Math.max(size, 1), PAGE_SIZE_MAX));
    }

    @Override
    public OnurimApplicationDetail getForReview(ManagementActor actor, Long id) {
        requireSuper(actor);
        return gateway.getForReview(actor.adminId(), id);
    }

    @Override
    public OnurimApplicationDetail approve(ManagementActor actor, Long id, OnurimCompanyType type) {
        requireSuper(actor);
        if (type == null) {
            throw new ShopBusinessException(ShopErrorCode.ONURIM_REVIEW_INVALID);
        }
        OnurimApplicationDetail result = gateway.approve(actor.adminId(), id, type);
        audit.recordAfterCommit(AuditEntry.of(AuditAction.ONURIM_APPLICATION_APPROVE, result.companyId(), null,
            "ONURIM_APPLICATION", id, "온우림 이용 신청 승인: " + companyLabel(result) + " → " + typeLabel(type)));
        return result;
    }

    @Override
    public OnurimApplicationDetail reject(ManagementActor actor, Long id, String reason) {
        requireSuper(actor);
        String trimmed = reason == null ? "" : reason.trim();
        if (trimmed.isEmpty() || trimmed.length() > REJECT_REASON_MAX) {
            throw new ShopBusinessException(ShopErrorCode.ONURIM_REVIEW_INVALID);
        }
        OnurimApplicationDetail result = gateway.reject(actor.adminId(), id, trimmed);
        audit.recordAfterCommit(AuditEntry.of(AuditAction.ONURIM_APPLICATION_REJECT, result.companyId(), null,
            "ONURIM_APPLICATION", id, "온우림 이용 신청 반려: " + companyLabel(result) + " — " + abbreviate(trimmed)));
        return result;
    }

    private static void requireSuper(ManagementActor actor) {
        if (actor.role() != ShopRole.SUPER_ADMIN) {
            throw new ShopBusinessException(ShopErrorCode.ACCESS_MANAGE_FORBIDDEN);
        }
    }

    private static String companyLabel(OnurimApplicationDetail d) {
        return d.companyName() == null || d.companyName().isBlank() ? "회사 " + d.companyId() : d.companyName();
    }

    private static String typeLabel(OnurimCompanyType type) {
        return switch (type) {
            case ORDERING -> "발주사";
            case VENDOR -> "수주사";
            case BOTH -> "수발주사";
        };
    }

    /** 감사 로그 요약은 500자 — 회사명과 함께 들어가므로 사유는 앞부분만 */
    private static String abbreviate(String text) {
        return text.length() <= 200 ? text : text.substring(0, 200) + "…";
    }

    private Long requirePartnerCompany(ManagementActor actor) {
        if (actor.role() != ShopRole.PARTNER_ADMIN) {
            throw new ShopBusinessException(ShopErrorCode.ACCESS_MANAGE_FORBIDDEN);
        }
        Long companyId = guard.requireManager(actor);
        if (companyId == null) {
            throw new ShopBusinessException(ShopErrorCode.ACCESS_MANAGE_FORBIDDEN);
        }
        return companyId;
    }
}
