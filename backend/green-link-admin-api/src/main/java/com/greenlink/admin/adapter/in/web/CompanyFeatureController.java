package com.greenlink.admin.adapter.in.web;

import com.greenlink.admin.adapter.in.web.dto.UpdateCompanyFeatureRequest;
import com.greenlink.core.application.companyfeature.dto.CompanyFeatureResult;
import com.greenlink.core.application.companyfeature.usecase.GetCompanyFeaturesUseCase;
import com.greenlink.core.application.companyfeature.usecase.UpdateCompanyFeatureUseCase;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/companies/{companyId}/features")
public class CompanyFeatureController {

    private final GetCompanyFeaturesUseCase getUseCase;
    private final UpdateCompanyFeatureUseCase updateUseCase;

    public CompanyFeatureController(GetCompanyFeaturesUseCase getUseCase, UpdateCompanyFeatureUseCase updateUseCase) {
        this.getUseCase = getUseCase;
        this.updateUseCase = updateUseCase;
    }

    @GetMapping
    public List<CompanyFeatureResult> list(@PathVariable Long companyId) {
        return getUseCase.getFeatures(companyId);
    }

    @PutMapping("/{code}")
    public CompanyFeatureResult update(@PathVariable Long companyId, @PathVariable String code,
                                       @RequestBody @Valid UpdateCompanyFeatureRequest request) {
        return updateUseCase.update(companyId, code, request.enabled());
    }
}
