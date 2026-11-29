package com.greenlink.core.application.settlement.service;

import com.greenlink.core.application.settlement.dto.AdminSettlementQuery;
import com.greenlink.core.application.settlement.dto.SettlementSummaryResult;
import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.company.port.CompanyRepository;
import com.greenlink.core.domain.settlement.model.SettlementType;
import com.greenlink.core.domain.settlement.port.SettlementQueryPort;
import com.greenlink.core.domain.settlement.port.SettlementQueryPort.CompanySettlementRaw;
import com.greenlink.core.domain.settlement.port.SettlementRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SettlementServiceTest {

    @Mock SettlementRepository settlementRepository;
    @Mock SettlementQueryPort settlementQueryPort;
    @Mock CompanyRepository companyRepository;

    private SettlementService service() {
        return new SettlementService(settlementRepository, settlementQueryPort, companyRepository);
    }

    private AdminSettlementQuery bothQuery() {
        return new AdminSettlementQuery("2026-11-01", "2026-11-30", SettlementType.BOTH);
    }

    @Test
    void both_vendorSideUsesSettlementAmountNotGrossAmount() {
        Company both = mock(Company.class);
        when(both.getId()).thenReturn(1L);
        when(both.getCompanyName()).thenReturn("수발주사");
        when(companyRepository.findAllByType(CompanyType.BOTH)).thenReturn(List.of(both));
        when(companyRepository.findAllByIdIn(anyList())).thenReturn(List.of(both));
        when(settlementQueryPort.sumByVendorCompany(any(), any()))
                .thenReturn(List.of(new CompanySettlementRaw(1L, 2, 100_000L, 94_000L)));
        when(settlementQueryPort.sumByOrderingCompany(any(), any()))
                .thenReturn(List.of(new CompanySettlementRaw(1L, 1, 50_000L, 0L)));

        List<SettlementSummaryResult> result = service().getAdminSettlements(bothQuery());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).vendorAmountTotal()).isEqualTo(94_000L);
        assertThat(result.get(0).orderAmountTotal()).isEqualTo(50_000L);
        assertThat(result.get(0).count()).isEqualTo(3);
    }

    @Test
    void both_noBothCompanies_returnsEmpty() {
        when(companyRepository.findAllByType(CompanyType.BOTH)).thenReturn(List.of());

        assertThat(service().getAdminSettlements(bothQuery())).isEmpty();
    }
}
