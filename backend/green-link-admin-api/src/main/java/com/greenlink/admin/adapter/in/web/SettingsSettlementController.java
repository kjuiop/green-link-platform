package com.greenlink.admin.adapter.in.web;

import com.greenlink.core.application.settlement.dto.AdminSettlementQuery;
import com.greenlink.core.application.settlement.dto.SettlementOrderResult;
import com.greenlink.core.application.settlement.dto.SettlementSummaryResult;
import com.greenlink.core.application.settlement.usecase.CancelSettlementUseCase;
import com.greenlink.core.application.settlement.usecase.CompleteSettlementUseCase;
import com.greenlink.core.application.settlement.usecase.ExportSettlementExcelUseCase;
import com.greenlink.core.application.settlement.usecase.GetSettingsSettlementDetailUseCase;
import com.greenlink.core.application.settlement.usecase.GetSettingsSettlementsUseCase;
import com.greenlink.core.domain.settlement.model.SettlementType;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/admin/settings/settlements")
public class SettingsSettlementController {

    private final GetSettingsSettlementsUseCase getSettingsSettlementsUseCase;
    private final GetSettingsSettlementDetailUseCase getSettingsSettlementDetailUseCase;
    private final CompleteSettlementUseCase completeSettlementUseCase;
    private final CancelSettlementUseCase cancelSettlementUseCase;
    private final ExportSettlementExcelUseCase exportSettlementExcelUseCase;

    public SettingsSettlementController(GetSettingsSettlementsUseCase getSettingsSettlementsUseCase,
                                        GetSettingsSettlementDetailUseCase getSettingsSettlementDetailUseCase,
                                        CompleteSettlementUseCase completeSettlementUseCase,
                                        CancelSettlementUseCase cancelSettlementUseCase,
                                        ExportSettlementExcelUseCase exportSettlementExcelUseCase) {
        this.getSettingsSettlementsUseCase = getSettingsSettlementsUseCase;
        this.getSettingsSettlementDetailUseCase = getSettingsSettlementDetailUseCase;
        this.completeSettlementUseCase = completeSettlementUseCase;
        this.cancelSettlementUseCase = cancelSettlementUseCase;
        this.exportSettlementExcelUseCase = exportSettlementExcelUseCase;
    }

    @GetMapping
    public ResponseEntity<List<SettlementSummaryResult>> getSummary(
            @RequestParam String fromDate,
            @RequestParam String toDate,
            @RequestParam SettlementType type) {
        return ResponseEntity.ok(getSettingsSettlementsUseCase.getSettingsSettlements(
                new AdminSettlementQuery(fromDate, toDate, type)));
    }

    @GetMapping("/excel")
    public ResponseEntity<byte[]> exportExcel(
            @RequestParam String fromDate,
            @RequestParam String toDate,
            @RequestParam SettlementType type,
            @RequestParam Long companyId) {
        List<SettlementOrderResult> orders = getSettingsSettlementDetailUseCase.getSettingsSettlementDetail(
                companyId, new AdminSettlementQuery(fromDate, toDate, type));
        byte[] data = exportSettlementExcelUseCase.exportWithFees(orders);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("settlement_" + fromDate + "_" + toDate + ".xlsx", StandardCharsets.UTF_8)
                .build());
        headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        return ResponseEntity.ok().headers(headers).body(data);
    }

    @GetMapping("/{companyId}")
    public ResponseEntity<List<SettlementOrderResult>> getDetail(
            @PathVariable Long companyId,
            @RequestParam String fromDate,
            @RequestParam String toDate,
            @RequestParam SettlementType type) {
        return ResponseEntity.ok(getSettingsSettlementDetailUseCase.getSettingsSettlementDetail(
                companyId, new AdminSettlementQuery(fromDate, toDate, type)));
    }

    @PostMapping("/{companyId}/complete")
    public ResponseEntity<Void> complete(
            @PathVariable Long companyId,
            @RequestParam String fromDate,
            @RequestParam String toDate,
            @RequestParam SettlementType type,
            Authentication auth) {
        Long adminId = Long.parseLong(auth.getName());
        completeSettlementUseCase.completeSettlement(companyId, type, fromDate, toDate, adminId);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{companyId}/complete")
    public ResponseEntity<Void> cancelComplete(
            @PathVariable Long companyId,
            @RequestParam String fromDate,
            @RequestParam String toDate,
            @RequestParam SettlementType type) {
        cancelSettlementUseCase.cancelSettlement(companyId, type, fromDate, toDate);
        return ResponseEntity.ok().build();
    }
}
