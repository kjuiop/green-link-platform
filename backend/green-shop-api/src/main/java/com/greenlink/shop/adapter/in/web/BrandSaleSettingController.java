package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.BulkMarginPreviewResponse;
import com.greenlink.shop.adapter.in.web.dto.BulkMarginRequest;
import com.greenlink.shop.adapter.in.web.dto.SaleSettingPageResponse;
import com.greenlink.shop.adapter.in.web.dto.SaleSettingResponse;
import com.greenlink.shop.adapter.in.web.dto.SaleSettingUpdateRequest;
import com.greenlink.shop.adapter.in.web.dto.SyncResultResponse;
import com.greenlink.shop.adapter.in.web.dto.VendorOptionResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.salesetting.dto.SaleSettingFilter;
import com.greenlink.shopcore.application.salesetting.usecase.BrandSaleSettingManagementUseCase;
import com.greenlink.shopcore.application.salesetting.usecase.BrandSaleSettingSyncUseCase;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/brands/{brandId}/onurim-products")
public class BrandSaleSettingController {

    private final BrandSaleSettingManagementUseCase managementUseCase;
    private final BrandSaleSettingSyncUseCase syncUseCase;

    public BrandSaleSettingController(BrandSaleSettingManagementUseCase managementUseCase,
                                      BrandSaleSettingSyncUseCase syncUseCase) {
        this.managementUseCase = managementUseCase;
        this.syncUseCase = syncUseCase;
    }

    @GetMapping
    public SaleSettingPageResponse list(@PathVariable Long brandId,
                                        @RequestParam(required = false) Long vendorCompanyId,
                                        @RequestParam(required = false) SaleSettingFilter.Status status,
                                        @RequestParam(required = false) String keyword,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "50") int size,
                                        @AuthenticationPrincipal ShopPrincipal principal) {
        return SaleSettingPageResponse.from(managementUseCase.list(principal.toActor(), brandId,
            new SaleSettingFilter(vendorCompanyId, status, keyword, page, size)));
    }

    @GetMapping("/vendors")
    public List<VendorOptionResponse> vendors(@PathVariable Long brandId, @AuthenticationPrincipal ShopPrincipal principal) {
        return managementUseCase.listVendors(principal.toActor(), brandId).stream().map(VendorOptionResponse::from).toList();
    }

    @PatchMapping("/{id}")
    public SaleSettingResponse update(@PathVariable Long brandId, @PathVariable Long id,
                                      @Valid @RequestBody SaleSettingUpdateRequest request,
                                      @AuthenticationPrincipal ShopPrincipal principal) {
        return SaleSettingResponse.from(managementUseCase.updateSale(
            principal.toActor(), brandId, id, request.salePrice(), request.displayYn()));
    }

    @PostMapping("/refresh")
    public SyncResultResponse refresh(@PathVariable Long brandId, @AuthenticationPrincipal ShopPrincipal principal) {
        return SyncResultResponse.from(syncUseCase.syncBrand(principal.toActor(), brandId));
    }

    @PostMapping("/bulk-margin/preview")
    public BulkMarginPreviewResponse previewBulkMargin(@PathVariable Long brandId,
                                                       @Valid @RequestBody BulkMarginRequest request,
                                                       @AuthenticationPrincipal ShopPrincipal principal) {
        return BulkMarginPreviewResponse.from(managementUseCase.previewBulkMargin(
            principal.toActor(), brandId, request.toCommand()));
    }

    @PostMapping("/bulk-margin/apply")
    public Map<String, Integer> applyBulkMargin(@PathVariable Long brandId,
                                                @Valid @RequestBody BulkMarginRequest request,
                                                @AuthenticationPrincipal ShopPrincipal principal) {
        return Map.of("updatedCount", managementUseCase.applyBulkMargin(principal.toActor(), brandId, request.toCommand()));
    }
}
