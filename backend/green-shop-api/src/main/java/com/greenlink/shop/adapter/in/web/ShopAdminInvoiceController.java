package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.InvoiceResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.deposit.dto.InvoiceView;
import com.greenlink.shopcore.application.deposit.usecase.ShopInvoiceUseCase;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;

/** 월말 청구서(#1121). 입금·미수 메뉴(/api/brands/*&#47;deposits/**) 권한 */
@RestController
@RequestMapping("/api/brands/{brandId}/deposits/customers/{customerId}")
public class ShopAdminInvoiceController {

    static final MediaType XLSX = MediaType.parseMediaType(
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ShopInvoiceUseCase invoiceUseCase;
    private final InvoiceExcelWriter excelWriter;

    public ShopAdminInvoiceController(ShopInvoiceUseCase invoiceUseCase, InvoiceExcelWriter excelWriter) {
        this.invoiceUseCase = invoiceUseCase;
        this.excelWriter = excelWriter;
    }

    /** month: YYYY-MM(필수). orderIds 가 없으면 그 달 주문 전부 */
    @GetMapping("/invoice")
    public InvoiceResponse invoice(@PathVariable Long brandId, @PathVariable Long customerId,
                                   @RequestParam String month,
                                   @RequestParam(required = false) List<Long> orderIds,
                                   @AuthenticationPrincipal ShopPrincipal principal) {
        return InvoiceResponse.from(load(principal, brandId, customerId, month, orderIds));
    }

    @GetMapping("/invoice.xlsx")
    public ResponseEntity<byte[]> excel(@PathVariable Long brandId, @PathVariable Long customerId,
                                        @RequestParam String month,
                                        @RequestParam(required = false) List<Long> orderIds,
                                        @AuthenticationPrincipal ShopPrincipal principal) {
        InvoiceView v = load(principal, brandId, customerId, month, orderIds);
        String name = "청구서_" + safe(v.customer().name()) + "_" + v.month() + ".xlsx";
        return ResponseEntity.ok()
            .contentType(XLSX)
            .header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(name, StandardCharsets.UTF_8).build().toString())
            .body(excelWriter.write(v));
    }

    private InvoiceView load(ShopPrincipal principal, Long brandId, Long customerId, String month, List<Long> orderIds) {
        YearMonth ym;
        try {
            ym = YearMonth.parse(month.trim());
        } catch (DateTimeParseException e) {
            throw new ShopBusinessException(ShopErrorCode.INVOICE_MONTH_INVALID);
        }
        return invoiceUseCase.invoice(principal.toActor(), brandId, customerId, ym,
            orderIds == null ? Set.of() : Set.copyOf(orderIds));
    }

    /** 파일 이름에 못 쓰는 글자 제거 */
    private static String safe(String name) {
        return name == null ? "고객" : name.replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
    }
}
