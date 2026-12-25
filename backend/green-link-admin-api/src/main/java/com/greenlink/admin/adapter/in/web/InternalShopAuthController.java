package com.greenlink.admin.adapter.in.web;

import com.greenlink.admin.adapter.in.web.dto.BatchShopAccountsRequest;
import com.greenlink.admin.adapter.in.web.dto.BatchShopCompaniesRequest;
import com.greenlink.admin.adapter.in.web.dto.InternalOnurimApproveRequest;
import com.greenlink.admin.adapter.in.web.dto.InternalOnurimRejectRequest;
import com.greenlink.admin.adapter.in.web.dto.OnurimApplicationApplyRequest;
import com.greenlink.admin.adapter.in.web.dto.ShopAccessGrantRequest;
import com.greenlink.admin.adapter.in.web.dto.ShopBusinessNoRequest;
import com.greenlink.admin.adapter.in.web.dto.ShopManagedAccountRequest;
import com.greenlink.admin.adapter.in.web.dto.ShopOnurimAccessRequest;
import com.greenlink.admin.adapter.in.web.dto.ShopPasswordSetupRequest;
import com.greenlink.admin.adapter.in.web.dto.ShopRoleChangeRequest;
import com.greenlink.admin.adapter.in.web.dto.ShopSignupRequest;
import com.greenlink.admin.adapter.in.web.dto.VerifyShopAccountRequest;
import com.greenlink.admin.security.InternalSecretVerifier;
import com.greenlink.core.application.auth.dto.AccountSummary;
import com.greenlink.core.application.auth.dto.CompanySummary;
import com.greenlink.core.application.auth.dto.ShopSignupResult;
import com.greenlink.core.application.auth.dto.VerifiedAccount;
import com.greenlink.core.application.auth.usecase.ShopAccessUseCase;
import com.greenlink.core.application.onurimapplication.dto.OnurimApplicationResult;
import com.greenlink.core.application.onurimapplication.dto.OnurimDocumentRequirement;
import com.greenlink.core.application.onurimapplication.usecase.ApplyOnurimUseCase;
import com.greenlink.core.application.onurimapplication.usecase.ApplyOnurimWithDocumentsUseCase;
import com.greenlink.core.application.onurimapplication.usecase.ShopOnurimReviewUseCase;
import com.greenlink.core.application.common.dto.PageResult;
import com.greenlink.core.domain.onurimapplication.model.OnurimApplicationStatus;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import com.greenlink.core.application.vendor.dto.SignupDocument;
import com.greenlink.core.application.auth.usecase.ShopManagedAccountUseCase;
import com.greenlink.core.application.auth.usecase.ShopSignupUseCase;
import com.greenlink.core.application.auth.usecase.VerifyAdminAccountUseCase;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/internal/shop-auth")
public class InternalShopAuthController {

    private static final String SECRET_HEADER = "X-Internal-Secret";
    private static final int MAX_REVIEW_PAGE_SIZE = 100;

    private final VerifyAdminAccountUseCase useCase;
    private final ShopSignupUseCase signupUseCase;
    private final ShopAccessUseCase accessUseCase;
    private final ShopManagedAccountUseCase managedAccountUseCase;
    private final ApplyOnurimUseCase onurimApplicationUseCase;
    private final ApplyOnurimWithDocumentsUseCase onurimWithDocumentsUseCase;
    private final ShopOnurimReviewUseCase onurimReviewUseCase;
    private final InternalSecretVerifier secretVerifier;

    public InternalShopAuthController(VerifyAdminAccountUseCase useCase,
                                      ShopSignupUseCase signupUseCase,
                                      ShopAccessUseCase accessUseCase,
                                      ShopManagedAccountUseCase managedAccountUseCase,
                                      ApplyOnurimUseCase onurimApplicationUseCase,
                                      ApplyOnurimWithDocumentsUseCase onurimWithDocumentsUseCase,
                                      ShopOnurimReviewUseCase onurimReviewUseCase,
                                      InternalSecretVerifier secretVerifier) {
        this.useCase = useCase;
        this.signupUseCase = signupUseCase;
        this.accessUseCase = accessUseCase;
        this.managedAccountUseCase = managedAccountUseCase;
        this.onurimApplicationUseCase = onurimApplicationUseCase;
        this.onurimWithDocumentsUseCase = onurimWithDocumentsUseCase;
        this.onurimReviewUseCase = onurimReviewUseCase;
        this.secretVerifier = secretVerifier;
    }

    @PostMapping("/verify")
    public VerifiedAccount verify(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                  @RequestBody @Valid VerifyShopAccountRequest req) {
        requireSecret(secret);
        return useCase.verify(req.loginId(), req.password());
    }

    @GetMapping("/accounts/{adminId}")
    public VerifiedAccount getAccount(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                      @PathVariable Long adminId) {
        requireSecret(secret);
        return useCase.getActiveAccount(adminId);
    }

    @PostMapping("/accounts/batch")
    public List<AccountSummary> getAccounts(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                            @RequestBody @Valid BatchShopAccountsRequest req) {
        requireSecret(secret);
        return useCase.getAccountSummaries(req.adminIds());
    }

    @PostMapping("/signup")
    public ShopSignupResult signup(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                   @RequestBody @Valid ShopSignupRequest req) {
        requireSecret(secret);
        return signupUseCase.signup(req.toCommand());
    }

    @PostMapping("/business-numbers/exists")
    public Map<String, Boolean> businessNoExists(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                                 @RequestBody @Valid ShopBusinessNoRequest req) {
        requireSecret(secret);
        return Map.of("exists", signupUseCase.existsBusinessNo(req.businessNo()));
    }

    @PostMapping("/access-grants")
    public VerifiedAccount grantAccess(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                       @RequestBody @Valid ShopAccessGrantRequest req) {
        requireSecret(secret);
        return accessUseCase.grant(req.adminId(), req.companyId(), req.role());
    }

    @PutMapping("/accounts/{adminId}/role")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeRole(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                           @PathVariable Long adminId,
                           @RequestBody @Valid ShopRoleChangeRequest req) {
        requireSecret(secret);
        accessUseCase.changeRole(adminId, req.role());
    }

    @PutMapping("/accounts/{adminId}/onurim-access")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeOnurimAccess(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                   @PathVariable Long adminId,
                                   @RequestBody @Valid ShopOnurimAccessRequest req) {
        requireSecret(secret);
        accessUseCase.changeOnurimAccess(adminId, req.companyId(), req.enabled());
    }

    @PostMapping("/companies/batch")
    public List<CompanySummary> getCompanies(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                             @RequestBody @Valid BatchShopCompaniesRequest req) {
        requireSecret(secret);
        return accessUseCase.getCompanySummaries(req.companyIds());
    }

    @PostMapping("/managed-accounts")
    public VerifiedAccount createManagedAccount(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                                @RequestBody @Valid ShopManagedAccountRequest req) {
        requireSecret(secret);
        return managedAccountUseCase.create(req.toCommand());
    }

    @PostMapping("/password-setup")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setupPassword(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                              @RequestBody @Valid ShopPasswordSetupRequest req) {
        requireSecret(secret);
        managedAccountUseCase.completePasswordSetup(req.loginId(), req.phone(), req.newPassword());
    }

    @PostMapping("/accounts/{adminId}/password-setup-reissue")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reissuePasswordSetup(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                     @PathVariable Long adminId) {
        requireSecret(secret);
        managedAccountUseCase.reissuePasswordSetup(adminId);
    }

    @PostMapping(value = "/onurim-applications", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public OnurimApplicationResult applyOnurim(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestPart("data") @Valid OnurimApplicationApplyRequest req,
            @RequestPart(value = "businessDoc", required = false) MultipartFile businessDoc,
            @RequestPart(value = "bankDoc", required = false) MultipartFile bankDoc) throws IOException {
        requireSecret(secret);
        return onurimWithDocumentsUseCase.apply(req.adminId(), req.companyId(), req.desiredType(), req.toInfo(),
            toDocument(businessDoc), toDocument(bankDoc));
    }

    @GetMapping("/onurim-applications/documents")
    public OnurimDocumentRequirement onurimDocumentRequirement(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestParam Long adminId,
            @RequestParam Long companyId) {
        requireSecret(secret);
        return onurimApplicationUseCase.getDocumentRequirement(adminId, companyId);
    }

    private SignupDocument toDocument(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) return null;
        return new SignupDocument(file.getOriginalFilename(), file.getBytes(), file.getContentType());
    }

    @GetMapping("/onurim-applications/latest")
    public ResponseEntity<OnurimApplicationResult> latestOnurimApplication(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestParam Long companyId) {
        requireSecret(secret);
        return onurimApplicationUseCase.getLatest(companyId)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.noContent().build());
    }

    // #1157 shop-admin 슈퍼관리자 온우림 이용 신청 목록·승인·반려 — operatorId 는 서비스에서 온우림 슈퍼관리자인지 확인
    @GetMapping("/onurim-applications")
    public PageResult<OnurimApplicationResult> listOnurimApplications(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestParam Long operatorId,
            @RequestParam(defaultValue = "PENDING") OnurimApplicationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        requireSecret(secret);
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_REVIEW_PAGE_SIZE),
            Sort.by(Sort.Direction.DESC, "id"));
        return PageResult.of(onurimReviewUseCase.list(operatorId, status, pageable));
    }

    @GetMapping("/onurim-applications/{id}")
    public OnurimApplicationResult getOnurimApplication(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @PathVariable Long id,
            @RequestParam Long operatorId) {
        requireSecret(secret);
        return onurimReviewUseCase.get(operatorId, id);
    }

    @PostMapping("/onurim-applications/{id}/approve")
    public OnurimApplicationResult approveOnurimApplication(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @PathVariable Long id,
            @RequestBody @Valid InternalOnurimApproveRequest req) {
        requireSecret(secret);
        return onurimReviewUseCase.approve(req.operatorId(), id, req.type());
    }

    @PostMapping("/onurim-applications/{id}/reject")
    public OnurimApplicationResult rejectOnurimApplication(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @PathVariable Long id,
            @RequestBody @Valid InternalOnurimRejectRequest req) {
        requireSecret(secret);
        return onurimReviewUseCase.reject(req.operatorId(), id, req.reason());
    }

    private void requireSecret(String provided) {
        secretVerifier.require(provided);
    }
}
