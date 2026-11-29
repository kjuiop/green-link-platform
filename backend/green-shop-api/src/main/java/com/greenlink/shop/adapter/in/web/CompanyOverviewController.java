package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.CompanyOverviewResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.admin.usecase.CompanyOverviewUseCase;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/companies")
public class CompanyOverviewController {

    private final CompanyOverviewUseCase companyOverviewUseCase;

    public CompanyOverviewController(CompanyOverviewUseCase companyOverviewUseCase) {
        this.companyOverviewUseCase = companyOverviewUseCase;
    }

    @GetMapping
    public List<CompanyOverviewResponse> list(@AuthenticationPrincipal ShopPrincipal principal) {
        return companyOverviewUseCase.list(principal.toActor()).stream().map(CompanyOverviewResponse::from).toList();
    }
}
