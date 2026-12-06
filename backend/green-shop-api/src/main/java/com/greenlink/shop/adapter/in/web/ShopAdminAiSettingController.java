package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.AiSettingRequest;
import com.greenlink.shop.adapter.in.web.dto.AiSettingResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.ai.usecase.AiSettingUseCase;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/companies/{companyId}/ai-settings")
public class ShopAdminAiSettingController {

    private final AiSettingUseCase useCase;

    public ShopAdminAiSettingController(AiSettingUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping
    public AiSettingResponse get(@PathVariable Long companyId, @AuthenticationPrincipal ShopPrincipal principal) {
        return AiSettingResponse.from(useCase.get(principal.toActor(), companyId));
    }

    @PutMapping
    public AiSettingResponse put(@PathVariable Long companyId, @Valid @RequestBody AiSettingRequest request,
                                 @AuthenticationPrincipal ShopPrincipal principal) {
        return AiSettingResponse.from(
            useCase.put(principal.toActor(), companyId, request.apiKey(), request.model(), request.enabled()));
    }

    @PostMapping("/verify")
    public AiSettingResponse verify(@PathVariable Long companyId, @AuthenticationPrincipal ShopPrincipal principal) {
        return AiSettingResponse.from(useCase.verify(principal.toActor(), companyId));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long companyId, @AuthenticationPrincipal ShopPrincipal principal) {
        useCase.delete(principal.toActor(), companyId);
    }
}
