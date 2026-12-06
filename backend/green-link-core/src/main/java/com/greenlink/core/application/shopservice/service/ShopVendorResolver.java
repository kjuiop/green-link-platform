package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.domain.admin.model.Admin;
import com.greenlink.core.domain.admin.port.AdminRepository;
import com.greenlink.core.domain.company.model.BusinessStatus;
import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.company.model.CompanyRegion;
import com.greenlink.core.domain.company.model.CompanyStatus;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.company.port.CompanyRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.shopservice.ShopServiceErrorCode;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** shop에 노출·주문 가능한 수주업체 자격(유형·활성·노출·영업중·활성 계정·지역)을 판정한다. */
@Component
public class ShopVendorResolver {

    private static final String ALL_SIGUNGU = "전체";

    public record Vendor(Company company, Long adminId, List<CompanyRegion> regions) {}

    private final CompanyRepository companyRepository;
    private final AdminRepository adminRepository;

    public ShopVendorResolver(CompanyRepository companyRepository, AdminRepository adminRepository) {
        this.companyRepository = companyRepository;
        this.adminRepository = adminRepository;
    }

    public List<Vendor> findAvailable(Collection<Long> companyIds) {
        if (companyIds.isEmpty()) return List.of();
        List<Long> ids = List.copyOf(companyIds);

        Map<Long, Long> adminByCompany = adminRepository.findAllActiveByCompanyIdIn(ids).stream()
                .collect(Collectors.toMap(Admin::getCompanyId, Admin::getId, Math::min));
        Map<Long, List<CompanyRegion>> regions = companyRepository.findRegionsByCompanyIdIn(ids);

        return companyRepository.findAllByIdIn(ids).stream()
                .filter(ShopVendorResolver::isOrderable)
                .filter(c -> adminByCompany.containsKey(c.getId()))
                .map(c -> new Vendor(c, adminByCompany.get(c.getId()), regions.getOrDefault(c.getId(), List.of())))
                .toList();
    }

    public Vendor require(Long companyId, String sido, String sigungu) {
        return findAvailable(List.of(companyId)).stream()
                .filter(v -> matchesRegion(v.regions(), sido, sigungu))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ShopServiceErrorCode.VENDOR_NOT_AVAILABLE));
    }

    public static boolean matchesRegion(List<CompanyRegion> regions, String sido, String sigungu) {
        if (sido == null || sido.isBlank()) return true;
        boolean anySigungu = sigungu == null || sigungu.isBlank();
        return regions.stream().anyMatch(r -> sido.equals(r.sido())
                && (anySigungu || ALL_SIGUNGU.equals(r.sigungu()) || sigungu.equals(r.sigungu())));
    }

    private static boolean isOrderable(Company c) {
        return (c.getType() == CompanyType.VENDOR || c.getType() == CompanyType.BOTH)
                && c.getStatus() == CompanyStatus.ACTIVE
                && c.isDisplayYn()
                && c.getBusinessStatus() != BusinessStatus.CLOSED;
    }
}
