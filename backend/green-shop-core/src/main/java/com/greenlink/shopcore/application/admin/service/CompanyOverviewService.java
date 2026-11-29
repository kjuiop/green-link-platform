package com.greenlink.shopcore.application.admin.service;

import com.greenlink.shopcore.application.admin.dto.CompanyOverview;
import com.greenlink.shopcore.application.admin.dto.ShopAdminView;
import com.greenlink.shopcore.application.admin.usecase.CompanyOverviewUseCase;
import com.greenlink.shopcore.application.admin.usecase.ShopAdminManagementUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.member.model.ShopAdminStatus;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class CompanyOverviewService implements CompanyOverviewUseCase {

    private final ShopAdminManagementUseCase managementUseCase;
    private final ShopBrandRepository brandRepository;

    public CompanyOverviewService(ShopAdminManagementUseCase managementUseCase, ShopBrandRepository brandRepository) {
        this.managementUseCase = managementUseCase;
        this.brandRepository = brandRepository;
    }

    @Override
    public List<CompanyOverview> list(ManagementActor actor) {
        if (actor.role() != ShopRole.SUPER_ADMIN) {
            throw new ShopBusinessException(ShopErrorCode.ACCESS_MANAGE_FORBIDDEN);
        }
        Map<Long, List<ShopAdminView>> byCompany = managementUseCase.list(actor, null, null).stream()
            .filter(v -> v.companyId() != null)
            .collect(Collectors.groupingBy(ShopAdminView::companyId, LinkedHashMap::new, Collectors.toList()));
        Map<Long, Long> brandCounts = brandRepository.findAll().stream()
            .collect(Collectors.groupingBy(ShopBrand::getCompanyId, Collectors.counting()));

        return byCompany.entrySet().stream()
            .map(e -> toOverview(e.getKey(), e.getValue(), brandCounts.getOrDefault(e.getKey(), 0L).intValue()))
            .sorted(Comparator.comparing(c -> c.companyName() == null ? "" : c.companyName()))
            .toList();
    }

    private CompanyOverview toOverview(Long companyId, List<ShopAdminView> members, int brandCount) {
        String name = members.stream().map(ShopAdminView::companyName).filter(n -> n != null).findFirst().orElse(null);
        boolean onurimEnabled = members.stream().anyMatch(ShopAdminView::companyOnurimEnabled);
        return new CompanyOverview(companyId, name, onurimEnabled,
            count(members, ShopAdminStatus.APPROVED), count(members, ShopAdminStatus.PENDING),
            count(members, ShopAdminStatus.SUSPENDED), brandCount,
            members.stream()
                .filter(m -> m.status() == ShopAdminStatus.APPROVED && m.role() == ShopRole.PARTNER_ADMIN)
                .map(m -> new CompanyOverview.PartnerAdmin(m.name(), m.loginId()))
                .toList());
    }

    private static int count(List<ShopAdminView> members, ShopAdminStatus status) {
        return (int) members.stream().filter(m -> m.status() == status).count();
    }
}
