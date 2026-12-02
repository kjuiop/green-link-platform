package com.greenlink.admin.adapter.in.web;

import com.greenlink.core.application.coupang.dto.CoupangSyncResult;
import com.greenlink.core.application.coupang.usecase.CollectCoupangOrdersUseCase;
import com.greenlink.core.domain.coupang.model.CoupangTriggerType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/coupang/orders")
public class CoupangOrderController {

    private final CollectCoupangOrdersUseCase collectUseCase;
    private final CoupangAccess access;

    public CoupangOrderController(CollectCoupangOrdersUseCase collectUseCase, CoupangAccess access) {
        this.collectUseCase = collectUseCase;
        this.access = access;
    }

    @PostMapping("/collect")
    public ResponseEntity<CoupangSyncResult> collect(Authentication auth,
                                                     @RequestParam(required = false) Long companyId) {
        return ResponseEntity.ok(collectUseCase.collect(access.targetCompanyId(auth, companyId),
                CoupangTriggerType.MANUAL));
    }
}
