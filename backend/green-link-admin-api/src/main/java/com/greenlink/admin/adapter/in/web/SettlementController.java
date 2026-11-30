package com.greenlink.admin.adapter.in.web;

import com.greenlink.core.application.settlement.dto.AdminSettlementQuery;
import com.greenlink.core.application.settlement.dto.MySettlementResult;
import com.greenlink.core.application.settlement.dto.SettlementOrderResult;
import com.greenlink.core.application.settlement.usecase.*;
import com.greenlink.core.domain.settlement.model.SettlementType;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
public class SettlementController {

    private final GetAdminSettlementDetailUseCase getAdminSettlementDetailUseCase;
    private final GetMySettlementUseCase getMySettlementUseCase;
    private final ExportSettlementExcelUseCase exportSettlementExcelUseCase;

    public SettlementController(GetAdminSettlementDetailUseCase getAdminSettlementDetailUseCase,
                                GetMySettlementUseCase getMySettlementUseCase,
                                ExportSettlementExcelUseCase exportSettlementExcelUseCase) {
        this.getAdminSettlementDetailUseCase = getAdminSettlementDetailUseCase;
        this.getMySettlementUseCase = getMySettlementUseCase;
        this.exportSettlementExcelUseCase = exportSettlementExcelUseCase;
    }

    @GetMapping("/api/admin/settlements/{companyId}")
    public ResponseEntity<List<SettlementOrderResult>> getAdminSettlementDetail(
            @PathVariable Long companyId,
            @RequestParam String fromDate,
            @RequestParam String toDate,
            @RequestParam SettlementType type) {
        return ResponseEntity.ok(getAdminSettlementDetailUseCase.getAdminSettlementDetail(
                companyId, new AdminSettlementQuery(fromDate, toDate, type)));
    }

    @GetMapping("/api/admin/settlements/excel")
    public ResponseEntity<byte[]> exportExcel(
            @RequestParam String fromDate,
            @RequestParam String toDate,
            @RequestParam SettlementType type,
            @RequestParam Long companyId) {
        List<SettlementOrderResult> orders = getAdminSettlementDetailUseCase.getAdminSettlementDetail(
                companyId, new AdminSettlementQuery(fromDate, toDate, type));
        byte[] data = exportSettlementExcelUseCase.export(orders);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("settlement_" + fromDate + "_" + toDate + ".xlsx", StandardCharsets.UTF_8)
                .build());
        headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        return ResponseEntity.ok().headers(headers).body(data);
    }

    @GetMapping("/api/settlements/my")
    public ResponseEntity<MySettlementResult> getMySettlement(
            @RequestParam String fromDate,
            @RequestParam String toDate,
            Authentication auth) {
        if (!(auth.getDetails() instanceof Long companyId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(getMySettlementUseCase.getMySettlement(companyId, fromDate, toDate));
    }
}
