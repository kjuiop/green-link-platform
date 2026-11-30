package com.greenlink.core.application.settlement.service;

import com.greenlink.core.application.settlement.dto.AdminSettlementQuery;
import com.greenlink.core.application.settlement.dto.SettlementOrderResult;
import com.greenlink.core.application.settlement.dto.SettlementSummaryResult;
import com.greenlink.core.application.settlement.usecase.GetSettingsSettlementDetailUseCase;
import com.greenlink.core.application.settlement.usecase.GetSettingsSettlementsUseCase;
import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.company.model.OrderingFeeDiscountType;
import com.greenlink.core.domain.company.port.CompanyRepository;
import com.greenlink.core.domain.settlement.model.Settlement;
import com.greenlink.core.domain.settlement.model.SettlementType;
import com.greenlink.core.domain.settlement.port.SettlementQueryPort;
import com.greenlink.core.domain.settlement.port.SettlementQueryPort.CompanySettlementRaw;
import com.greenlink.core.domain.settlement.port.SettlementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class SettingsSettlementService implements GetSettingsSettlementsUseCase, GetSettingsSettlementDetailUseCase {

    private static final Side EMPTY = new Side(0, 0, 0, 0);

    /** 한쪽 면(수주 또는 발주)의 집계. fee는 수주면에서는 수주 수수료, 발주면에서는 수수료 감면. */
    private record Side(long count, long gross, long fee, long settlement) {}

    private final SettlementRepository settlementRepository;
    private final SettlementQueryPort settlementQueryPort;
    private final CompanyRepository companyRepository;

    public SettingsSettlementService(SettlementRepository settlementRepository,
                                     SettlementQueryPort settlementQueryPort,
                                     CompanyRepository companyRepository) {
        this.settlementRepository = settlementRepository;
        this.settlementQueryPort = settlementQueryPort;
        this.companyRepository = companyRepository;
    }

    @Override
    public List<SettlementSummaryResult> getSettingsSettlements(AdminSettlementQuery query) {
        SettlementType type = query.type();
        boolean withVendor = type != SettlementType.ORDERING;
        boolean withOrdering = type != SettlementType.VENDOR;

        List<CompanySettlementRaw> vendorRaws = withVendor
                ? settlementQueryPort.sumByVendorCompany(query.fromDate(), query.toDate()) : List.of();
        List<CompanySettlementRaw> orderingRaws = withOrdering
                ? settlementQueryPort.sumByOrderingCompany(query.fromDate(), query.toDate()) : List.of();

        Set<Long> ids = new LinkedHashSet<>();
        if (type == SettlementType.BOTH) {
            ids.addAll(companyRepository.findAllByType(CompanyType.BOTH).stream().map(Company::getId).toList());
            if (ids.isEmpty()) return List.of();
            vendorRaws = vendorRaws.stream().filter(r -> ids.contains(r.companyId())).toList();
            orderingRaws = orderingRaws.stream().filter(r -> ids.contains(r.companyId())).toList();
            ids.clear();
        }
        vendorRaws.forEach(r -> ids.add(r.companyId()));
        orderingRaws.forEach(r -> ids.add(r.companyId()));
        if (ids.isEmpty()) return List.of();

        Map<Long, Company> companyMap = companyRepository.findAllByIdIn(new ArrayList<>(ids)).stream()
                .collect(Collectors.toMap(Company::getId, Function.identity()));

        Map<Long, Side> vendorSides = vendorRaws.stream()
                .collect(Collectors.toMap(CompanySettlementRaw::companyId, r -> new Side(
                        r.count(), r.orderAmountSum(), r.vendorFeeSum(), r.vendorAmountSum())));
        Map<Long, Side> orderingSides = orderingSides(orderingRaws, companyMap, query);

        Map<Long, Settlement> settled = settlementsOf(type, ids, query);

        return ids.stream().map(id -> {
            Company company = companyMap.get(id);
            Side v = vendorSides.getOrDefault(id, EMPTY);
            Side o = orderingSides.getOrDefault(id, EMPTY);
            Settlement s = settled.get(id);
            return new SettlementSummaryResult(
                    id,
                    company != null ? company.getCompanyName() : "",
                    type == SettlementType.BOTH ? "BOTH" : company != null ? company.getType().name() : "",
                    (int) (v.count() + o.count()),
                    o.gross(), o.fee(), o.settlement(),
                    v.gross(), v.fee(), v.settlement(),
                    s != null,
                    s != null ? s.getCompletedAt() : null);
        }).toList();
    }

    private Map<Long, Side> orderingSides(List<CompanySettlementRaw> raws, Map<Long, Company> companyMap, AdminSettlementQuery query) {
        List<Long> discounted = raws.stream()
                .map(CompanySettlementRaw::companyId)
                .filter(id -> hasDiscount(companyMap.get(id)))
                .toList();

        Map<Long, Long> discountByCompany = new HashMap<>();
        if (!discounted.isEmpty()) {
            for (var fee : settlementQueryPort.findVendorFeesByOrderingCompanies(discounted, query.fromDate(), query.toDate())) {
                Company company = companyMap.get(fee.orderingCompanyId());
                discountByCompany.merge(fee.orderingCompanyId(), company.calcOrderingDiscount(fee.vendorFee()), Long::sum);
            }
        }

        return raws.stream().collect(Collectors.toMap(CompanySettlementRaw::companyId, r -> {
            long discount = discountByCompany.getOrDefault(r.companyId(), 0L);
            return new Side(r.count(), r.orderAmountSum(), discount, r.orderAmountSum() - discount);
        }));
    }

    private boolean hasDiscount(Company company) {
        return company != null
                && company.getOrderingFeeDiscountType() != null
                && company.getOrderingFeeDiscountType() != OrderingFeeDiscountType.NONE;
    }

    private Map<Long, Settlement> settlementsOf(SettlementType type, Set<Long> ids, AdminSettlementQuery query) {
        if (type != SettlementType.VENDOR && type != SettlementType.ORDERING) return Map.of();
        return settlementRepository
                .findAllByCompanyIdsAndTypeAndPeriod(new ArrayList<>(ids), type, query.fromDate(), query.toDate())
                .stream()
                .collect(Collectors.toMap(Settlement::getCompanyId, Function.identity(), (a, b) -> a));
    }

    @Override
    public List<SettlementOrderResult> getSettingsSettlementDetail(Long companyId, AdminSettlementQuery query) {
        boolean isOrdering = query.type() == SettlementType.ORDERING;
        List<SettlementQueryPort.OrderSettlementRaw> raws = isOrdering
                ? settlementQueryPort.findDeliveredOrdersByOrderingCompany(companyId, query.fromDate(), query.toDate())
                : settlementQueryPort.findDeliveredOrdersByVendorCompany(companyId, query.fromDate(), query.toDate());

        List<Long> counterpartIds = raws.stream()
                .map(SettlementQueryPort.OrderSettlementRaw::counterpartCompanyId)
                .filter(id -> id != null)
                .distinct().toList();
        Map<Long, String> nameMap = companyRepository.findAllByIdIn(counterpartIds).stream()
                .collect(Collectors.toMap(Company::getId, Company::getCompanyName));

        Company orderingCompany = isOrdering
                ? companyRepository.findById(companyId)
                        .orElseThrow(() -> new IllegalStateException("Company not found: " + companyId))
                : null;

        return raws.stream().map(r -> {
            String counterpart = r.counterpartCompanyId() != null ? nameMap.getOrDefault(r.counterpartCompanyId(), "") : "";
            return isOrdering
                    ? SettlementOrderResult.forOrderingForAdmin(r, counterpart, orderingCompany)
                    : SettlementOrderResult.forVendor(r, counterpart);
        }).toList();
    }
}
