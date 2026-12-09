package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.AuditLogListResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.audit.usecase.AuditLogQueryUseCase;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** 감사 로그(#1068) — 슈퍼=전체, 파트너=자기 회사(서비스에서 강제). 노출은 메뉴 권한으로 조정. */
@RestController
@RequestMapping("/api/audit-logs")
public class ShopAdminAuditLogController {

    private final AuditLogQueryUseCase useCase;

    public ShopAdminAuditLogController(AuditLogQueryUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping
    public AuditLogListResponse list(@RequestParam(required = false) Long companyId,
                                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                     @RequestParam(required = false) AuditAction action,
                                     @RequestParam(required = false) Long actorAdminId,
                                     @RequestParam(defaultValue = "0") int page,
                                     @RequestParam(defaultValue = "50") int size,
                                     @AuthenticationPrincipal ShopPrincipal principal) {
        return AuditLogListResponse.from(
            useCase.list(principal.toActor(), companyId, from, to, action, actorAdminId, page, size));
    }
}
