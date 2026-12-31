package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.customer.importing.CustomerImportChunkResult;
import com.greenlink.shopcore.application.customer.importing.CustomerImportPreview;
import com.greenlink.shopcore.application.customer.importing.CustomerImportUseCase;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

/**
 * 고객 엑셀 가져오기(#1220). 미리보기(파일 업로드, 저장 안 함) → 확정(묶음마다 저장).
 * 경로가 고객 관리 메뉴 아래라 메뉴 권한을 따르고, 서비스가 슈퍼·파트너 관리자인지 한 번 더 확인한다.
 */
@RestController
@RequestMapping("/api/brands/{brandId}/customers/import")
public class ShopAdminCustomerImportController {

    private final CustomerImportUseCase importUseCase;
    private final CustomerExcelReader reader;

    public ShopAdminCustomerImportController(CustomerImportUseCase importUseCase, CustomerExcelReader reader) {
        this.importUseCase = importUseCase;
        this.reader = reader;
    }

    @PostMapping(value = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CustomerImportPreview preview(@PathVariable Long brandId, @RequestPart("file") MultipartFile file,
                                         @AuthenticationPrincipal ShopPrincipal principal) {
        if (file.isEmpty()) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_IMPORT_FILE_INVALID);
        }
        try (InputStream in = file.getInputStream()) {
            return importUseCase.preview(principal.toActor(), brandId, reader.read(in));
        } catch (IOException e) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_IMPORT_FILE_INVALID);
        }
    }

    /** segmentMap: 엑셀 고객구분 값 → 개인·기업. offset·limit 로 나눠 보낸다(한 번에 최대 500명) */
    public record CommitRequest(Map<String, ShopCustomerSegment> segmentMap, Integer offset, Integer limit) {}

    @PostMapping("/{token}/commit")
    public CustomerImportChunkResult commit(@PathVariable Long brandId, @PathVariable String token,
                                            @RequestBody CommitRequest request,
                                            @AuthenticationPrincipal ShopPrincipal principal) {
        return importUseCase.commit(principal.toActor(), brandId, token, request.segmentMap(),
            request.offset() == null ? 0 : request.offset(), request.limit() == null ? 200 : request.limit());
    }
}
