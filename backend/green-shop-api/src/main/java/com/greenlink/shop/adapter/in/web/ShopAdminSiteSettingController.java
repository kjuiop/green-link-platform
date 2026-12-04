package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.SiteSettingRequest;
import com.greenlink.shop.adapter.in.web.dto.SiteSettingResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.sitesetting.dto.SiteSettingTestResult;
import com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingUseCase;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 사이트 공통 외부 API 키 (슈퍼관리자 전용, /api/admin/** 는 SecurityConfig 에서도 SUPER_ADMIN 만). */
@RestController
@RequestMapping("/api/admin/site-settings")
public class ShopAdminSiteSettingController {

    private final SiteSettingUseCase useCase;

    public ShopAdminSiteSettingController(SiteSettingUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping
    public List<SiteSettingResponse> list(@AuthenticationPrincipal ShopPrincipal principal) {
        return useCase.list(principal.toActor()).stream().map(SiteSettingResponse::from).toList();
    }

    @PutMapping("/{key}")
    public SiteSettingResponse put(@PathVariable String key, @Valid @RequestBody SiteSettingRequest request,
                                   @AuthenticationPrincipal ShopPrincipal principal) {
        return SiteSettingResponse.from(useCase.put(principal.toActor(), key, request.value()));
    }

    @PostMapping("/{key}/test")
    public SiteSettingTestResult test(@PathVariable String key, @AuthenticationPrincipal ShopPrincipal principal) {
        return useCase.test(principal.toActor(), key);
    }
}
