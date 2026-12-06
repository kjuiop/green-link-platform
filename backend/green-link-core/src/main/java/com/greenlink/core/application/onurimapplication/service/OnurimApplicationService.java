package com.greenlink.core.application.onurimapplication.service;

import com.greenlink.core.application.onurimapplication.dto.OnurimApplicationResult;
import com.greenlink.core.application.onurimapplication.dto.OnurimDocumentRequirement;
import com.greenlink.core.application.onurimapplication.usecase.ApplyOnurimUseCase;
import com.greenlink.core.application.onurimapplication.usecase.ManageOnurimApplicationUseCase;
import com.greenlink.core.domain.admin.model.Admin;
import com.greenlink.core.domain.admin.port.AdminRepository;
import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.company.model.CompanyRegion;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.company.port.CompanyRepository;
import com.greenlink.core.domain.companyfeature.model.CompanyFeature;
import com.greenlink.core.domain.companyfeature.port.CompanyFeatureRepository;
import com.greenlink.core.domain.onurimapplication.model.OnurimApplication;
import com.greenlink.core.domain.onurimapplication.model.OnurimApplicationInfo;
import com.greenlink.core.domain.onurimapplication.model.OnurimApplicationStatus;
import com.greenlink.core.domain.onurimapplication.port.OnurimApplicationRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.auth.AuthErrorCode;
import com.greenlink.core.global.exception.company.CompanyErrorCode;
import com.greenlink.core.global.exception.onurimapplication.OnurimApplicationErrorCode;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class OnurimApplicationService implements ApplyOnurimUseCase, ManageOnurimApplicationUseCase {

    private final OnurimApplicationRepository applicationRepository;
    private final CompanyRepository companyRepository;
    private final AdminRepository adminRepository;
    private final CompanyFeatureRepository featureRepository;

    public OnurimApplicationService(OnurimApplicationRepository applicationRepository,
                                    CompanyRepository companyRepository,
                                    AdminRepository adminRepository,
                                    CompanyFeatureRepository featureRepository) {
        this.applicationRepository = applicationRepository;
        this.companyRepository = companyRepository;
        this.adminRepository = adminRepository;
        this.featureRepository = featureRepository;
    }

    @Override
    @Transactional
    public OnurimApplicationResult apply(Long adminId, Long companyId, CompanyType desiredType,
                                         OnurimApplicationInfo info, String businessRegUrl, String bankBookUrl) {
        Admin admin = loadApplicant(adminId, companyId);
        Company company = loadApplicableCompany(companyId);
        if (applicationRepository.existsPendingByCompanyId(companyId)) {
            throw new BusinessException(OnurimApplicationErrorCode.ALREADY_PENDING);
        }
        validateDocuments(company, businessRegUrl, bankBookUrl);
        OnurimApplication saved;
        try {
            saved = applicationRepository.save(
                OnurimApplication.request(companyId, adminId, desiredType, info, businessRegUrl, bankBookUrl));
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(OnurimApplicationErrorCode.ALREADY_PENDING);
        }
        return toResult(saved, company, admin);
    }

    @Override
    public OnurimDocumentRequirement getDocumentRequirement(Long adminId, Long companyId) {
        loadApplicant(adminId, companyId);
        Company company = companyRepository.findById(companyId)
            .orElseThrow(() -> new BusinessException(CompanyErrorCode.COMPANY_NOT_FOUND));
        return requirementOf(company);
    }

    @Override
    public void ensureApplicable(Long adminId, Long companyId) {
        loadApplicant(adminId, companyId);
        loadApplicableCompany(companyId);
        if (applicationRepository.existsPendingByCompanyId(companyId)) {
            throw new BusinessException(OnurimApplicationErrorCode.ALREADY_PENDING);
        }
    }

    private Admin loadApplicant(Long adminId, Long companyId) {
        Admin admin = adminRepository.findById(adminId)
            .filter(a -> !a.isDeleted())
            .orElseThrow(() -> new BusinessException(AuthErrorCode.SHOP_ACCESS_ADMIN_NOT_FOUND));
        if (!companyId.equals(admin.getCompanyId())) {
            throw new BusinessException(OnurimApplicationErrorCode.APPLICANT_MISMATCH);
        }
        return admin;
    }

    private Company loadApplicableCompany(Long companyId) {
        Company company = companyRepository.findById(companyId)
            .orElseThrow(() -> new BusinessException(CompanyErrorCode.COMPANY_NOT_FOUND));
        if (company.isOnurimEnabled()) {
            throw new BusinessException(OnurimApplicationErrorCode.ALREADY_ENABLED);
        }
        return company;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private OnurimDocumentRequirement requirementOf(Company company) {
        return new OnurimDocumentRequirement(isBlank(company.getBusinessRegUrl()), isBlank(company.getBankBookUrl()));
    }

    private void validateDocuments(Company company, String businessRegUrl, String bankBookUrl) {
        OnurimDocumentRequirement need = requirementOf(company);
        if ((need.needsBusinessReg() && businessRegUrl == null) || (need.needsBankBook() && bankBookUrl == null)) {
            throw new BusinessException(OnurimApplicationErrorCode.DOCUMENT_REQUIRED);
        }
        if ((!need.needsBusinessReg() && businessRegUrl != null) || (!need.needsBankBook() && bankBookUrl != null)) {
            throw new BusinessException(OnurimApplicationErrorCode.DOCUMENT_NOT_ALLOWED);
        }
    }

    @Override
    public Optional<OnurimApplicationResult> getLatest(Long companyId) {
        return applicationRepository.findLatestByCompanyId(companyId).map(this::toResult);
    }

    @Override
    public Page<OnurimApplicationResult> list(OnurimApplicationStatus status, Pageable pageable) {
        Page<OnurimApplication> page = applicationRepository.findAllByStatus(status, pageable);
        List<OnurimApplication> apps = page.getContent();
        Map<Long, Company> companies = companyRepository
            .findAllByIdIn(apps.stream().map(OnurimApplication::getCompanyId).distinct().toList())
            .stream().collect(Collectors.toMap(Company::getId, Function.identity()));
        Map<Long, Admin> admins = adminRepository
            .findAllByIdIn(apps.stream().map(OnurimApplication::getApplicantAdminId).distinct().toList())
            .stream().collect(Collectors.toMap(Admin::getId, Function.identity()));
        return page.map(a -> toResult(a, companies.get(a.getCompanyId()), admins.get(a.getApplicantAdminId())));
    }

    @Override
    public OnurimApplicationResult get(Long id) {
        return toResult(find(id));
    }

    @Override
    @Transactional
    public OnurimApplicationResult approve(Long id, CompanyType type, Long operatorId) {
        OnurimApplication application = find(id);
        Company company = companyRepository.findById(application.getCompanyId())
            .orElseThrow(() -> new BusinessException(CompanyErrorCode.COMPANY_NOT_FOUND));
        Admin applicant = adminRepository.findById(application.getApplicantAdminId())
            .filter(a -> !a.isDeleted())
            .orElseThrow(() -> new BusinessException(AuthErrorCode.SHOP_ACCESS_ADMIN_NOT_FOUND));

        application.approve(type, operatorId, LocalDateTime.now());
        if (company.isOnurimEnabled()) {
            throw new BusinessException(OnurimApplicationErrorCode.ALREADY_ENABLED);
        }

        OnurimApplicationInfo info = application.getInfo();
        company.updatePhone(info.companyPhone());
        company.updateInfo(company.getCompanyName(), company.getBusinessNo(),
            info.faxNumber() != null ? info.faxNumber() : company.getFaxNumber(),
            info.address(), info.detailAddress());
        company.changeTaxInvoiceEmail(info.taxInvoiceEmail());
        if (isBlank(company.getBusinessRegUrl()) && application.getBusinessRegUrl() != null) {
            company.updateDocumentUrl("businessReg", application.getBusinessRegUrl());
        }
        if (isBlank(company.getBankBookUrl()) && application.getBankBookUrl() != null) {
            company.updateDocumentUrl("bankBook", application.getBankBookUrl());
        }
        company.enableOnurim(type);
        boolean vendor = type == CompanyType.VENDOR || type == CompanyType.BOTH;
        if (vendor) {
            company.updateBankAccount(info.bankName(), info.accountNumber(), info.accountHolder());
        }
        companyRepository.save(company);

        if (vendor) {
            companyRepository.saveRegions(company.getId(), info.regions().stream()
                .map(r -> CompanyRegion.of(company.getId(), r.sido(), r.sigungu()))
                .toList());
        }

        // 온우림 이용 신청은 shop-admin 에서만 들어온다(shop 회사). 발주사·수발주사로 승인하면 shop 대리 발주를 함께 켠다
        // — 따로 켜지 않으면 shop 주문이 온우림 발주에서 막힌다. 슈퍼관리자는 기능 관리에서 끌 수 있다.
        if (CompanyFeature.SHOP_ORDER.isAllowedFor(type)) {
            featureRepository.upsert(company.getId(), CompanyFeature.SHOP_ORDER, true);
        }

        applicant.enableOnurim();
        adminRepository.save(applicant);
        return toResult(applicationRepository.save(application), company, applicant);
    }

    @Override
    @Transactional
    public OnurimApplicationResult reject(Long id, String reason, Long operatorId) {
        OnurimApplication application = find(id);
        application.reject(reason, operatorId, LocalDateTime.now());
        return toResult(applicationRepository.save(application));
    }

    private OnurimApplication find(Long id) {
        return applicationRepository.findById(id)
            .orElseThrow(() -> new BusinessException(OnurimApplicationErrorCode.NOT_FOUND));
    }

    private OnurimApplicationResult toResult(OnurimApplication a) {
        Company company = companyRepository.findById(a.getCompanyId()).orElse(null);
        Admin admin = adminRepository.findById(a.getApplicantAdminId()).orElse(null);
        return toResult(a, company, admin);
    }

    private OnurimApplicationResult toResult(OnurimApplication a, Company company, Admin admin) {
        OnurimApplicationInfo i = a.getInfo();
        return new OnurimApplicationResult(
            a.getId(), a.getCompanyId(), company != null ? company.getCompanyName() : null,
            a.getApplicantAdminId(), admin != null ? admin.getName() : null,
            a.getDesiredType(), a.getStatus(),
            i.companyPhone(), i.address(), i.detailAddress(), i.taxInvoiceEmail(), i.memo(),
            i.faxNumber(), i.bankName(), i.accountNumber(), i.accountHolder(), i.regions(),
            a.getBusinessRegUrl(), a.getBankBookUrl(),
            a.getApprovedType(), a.getRejectReason(), a.getProcessedAt(), a.getCreatedAt());
    }
}
