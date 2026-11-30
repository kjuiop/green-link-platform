package com.greenlink.core.application.settlement.service;

import com.greenlink.core.application.settlement.dto.AdminSettlementQuery;
import com.greenlink.core.application.settlement.dto.SettlementOrderResult;
import com.greenlink.core.application.settlement.dto.SettlementSummaryResult;
import com.greenlink.core.domain.company.model.BusinessStatus;
import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.company.model.CompanyStatus;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.company.model.OrderingFeeDiscountType;
import com.greenlink.core.domain.company.port.CompanyRepository;
import com.greenlink.core.domain.settlement.model.SettlementType;
import com.greenlink.core.domain.settlement.port.SettlementQueryPort;
import com.greenlink.core.domain.settlement.port.SettlementQueryPort.CompanySettlementRaw;
import com.greenlink.core.domain.settlement.port.SettlementQueryPort.OrderSettlementRaw;
import com.greenlink.core.domain.settlement.port.SettlementQueryPort.OrderingFeeRaw;
import com.greenlink.core.domain.settlement.port.SettlementRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SettingsSettlementServiceTest {

    @Mock SettlementRepository settlementRepository;
    @Mock SettlementQueryPort settlementQueryPort;
    @Mock CompanyRepository companyRepository;

    private SettingsSettlementService service() {
        lenient().when(settlementRepository.findAllByCompanyIdsAndTypeAndPeriod(anyList(), any(), any(), any()))
                .thenReturn(List.of());
        return new SettingsSettlementService(settlementRepository, settlementQueryPort, companyRepository);
    }

    private AdminSettlementQuery query(SettlementType type) {
        return new AdminSettlementQuery("2026-11-01", "2026-11-30", type);
    }

    private Company company(long id, CompanyType type, OrderingFeeDiscountType discount, long value) {
        Company c = Company.of(id, "111-11-1111" + id, "회사" + id, null, null, null, null, null,
                type, CompanyStatus.ACTIVE, true, null, null, null, null, null, BusinessStatus.OPEN);
        c.changeOrderingFeeDiscount(discount, value);
        return c;
    }

    @Test
    void vendorTab_settlementIsGrossMinusFee() {
        Company vendor = company(1L, CompanyType.VENDOR, OrderingFeeDiscountType.NONE, 0);
        when(settlementQueryPort.sumByVendorCompany(any(), any()))
                .thenReturn(List.of(new CompanySettlementRaw(1L, 2, 100_000L, 94_000L, 6_000L)));
        when(companyRepository.findAllByIdIn(anyList())).thenReturn(List.of(vendor));

        SettlementSummaryResult r = service().getSettingsSettlements(query(SettlementType.VENDOR)).get(0);

        assertThat(r.vendorGrossTotal()).isEqualTo(100_000L);
        assertThat(r.vendorFeeTotal()).isEqualTo(6_000L);
        assertThat(r.vendorAmountTotal()).isEqualTo(94_000L);
        assertThat(r.vendorGrossTotal() - r.vendorFeeTotal()).isEqualTo(r.vendorAmountTotal());
        assertThat(r.completed()).isFalse();
        verify(settlementQueryPort, never()).sumByOrderingCompany(any(), any());
    }

    @Test
    void orderingTab_noDiscount_settlementEqualsGrossAndSkipsFeeQuery() {
        Company ordering = company(2L, CompanyType.ORDERING, OrderingFeeDiscountType.NONE, 0);
        when(settlementQueryPort.sumByOrderingCompany(any(), any()))
                .thenReturn(List.of(new CompanySettlementRaw(2L, 3, 150_000L, 0L, 0L)));
        when(companyRepository.findAllByIdIn(anyList())).thenReturn(List.of(ordering));

        SettlementSummaryResult r = service().getSettingsSettlements(query(SettlementType.ORDERING)).get(0);

        assertThat(r.orderAmountTotal()).isEqualTo(150_000L);
        assertThat(r.orderingDiscountTotal()).isZero();
        assertThat(r.orderingSettlementTotal()).isEqualTo(150_000L);
        verify(settlementQueryPort, never()).findVendorFeesByOrderingCompanies(anyCollection(), anyString(), anyString());
    }

    @Test
    void orderingTab_fixedDiscount_isAppliedPerOrderCappedByFee() {
        Company ordering = company(2L, CompanyType.ORDERING, OrderingFeeDiscountType.FIXED, 2_000L);
        when(settlementQueryPort.sumByOrderingCompany(any(), any()))
                .thenReturn(List.of(new CompanySettlementRaw(2L, 2, 100_000L, 0L, 0L)));
        when(settlementQueryPort.findVendorFeesByOrderingCompanies(anyCollection(), any(), any()))
                .thenReturn(List.of(new OrderingFeeRaw(2L, 3_000L), new OrderingFeeRaw(2L, 1_000L)));
        when(companyRepository.findAllByIdIn(anyList())).thenReturn(List.of(ordering));

        SettlementSummaryResult r = service().getSettingsSettlements(query(SettlementType.ORDERING)).get(0);

        assertThat(r.orderingDiscountTotal()).isEqualTo(3_000L);
        assertThat(r.orderingSettlementTotal()).isEqualTo(97_000L);
    }

    @Test
    void orderingTab_percentDiscount_roundsPerOrder() {
        Company ordering = company(2L, CompanyType.ORDERING, OrderingFeeDiscountType.PERCENT, 50);
        when(settlementQueryPort.sumByOrderingCompany(any(), any()))
                .thenReturn(List.of(new CompanySettlementRaw(2L, 2, 60_000L, 0L, 0L)));
        when(settlementQueryPort.findVendorFeesByOrderingCompanies(anyCollection(), any(), any()))
                .thenReturn(List.of(new OrderingFeeRaw(2L, 3_001L), new OrderingFeeRaw(2L, 3_001L)));
        when(companyRepository.findAllByIdIn(anyList())).thenReturn(List.of(ordering));

        SettlementSummaryResult r = service().getSettingsSettlements(query(SettlementType.ORDERING)).get(0);

        assertThat(r.orderingDiscountTotal()).isEqualTo(2 * 1_501L);
        assertThat(r.orderingSettlementTotal()).isEqualTo(60_000L - 3_002L);
    }

    @Test
    void bothTab_combinesVendorAndOrderingSides() {
        Company both = company(1L, CompanyType.BOTH, OrderingFeeDiscountType.FIXED, 1_000L);
        when(companyRepository.findAllByType(CompanyType.BOTH)).thenReturn(List.of(both));
        when(companyRepository.findAllByIdIn(anyList())).thenReturn(List.of(both));
        when(settlementQueryPort.sumByVendorCompany(any(), any()))
                .thenReturn(List.of(
                        new CompanySettlementRaw(1L, 2, 100_000L, 94_000L, 6_000L),
                        new CompanySettlementRaw(9L, 1, 10_000L, 7_000L, 3_000L)));
        when(settlementQueryPort.sumByOrderingCompany(any(), any()))
                .thenReturn(List.of(new CompanySettlementRaw(1L, 1, 50_000L, 0L, 0L)));
        when(settlementQueryPort.findVendorFeesByOrderingCompanies(anyCollection(), any(), any()))
                .thenReturn(List.of(new OrderingFeeRaw(1L, 3_000L)));

        List<SettlementSummaryResult> result = service().getSettingsSettlements(query(SettlementType.BOTH));

        assertThat(result).hasSize(1);
        SettlementSummaryResult r = result.get(0);
        assertThat(r.companyType()).isEqualTo("BOTH");
        assertThat(r.count()).isEqualTo(3);
        assertThat(r.vendorAmountTotal()).isEqualTo(94_000L);
        assertThat(r.vendorFeeTotal()).isEqualTo(6_000L);
        assertThat(r.orderAmountTotal()).isEqualTo(50_000L);
        assertThat(r.orderingDiscountTotal()).isEqualTo(1_000L);
        assertThat(r.orderingSettlementTotal()).isEqualTo(49_000L);
    }

    @Test
    void bothTab_noBothCompanies_returnsEmpty() {
        when(companyRepository.findAllByType(CompanyType.BOTH)).thenReturn(List.of());
        when(settlementQueryPort.sumByVendorCompany(any(), any())).thenReturn(List.of());
        when(settlementQueryPort.sumByOrderingCompany(any(), any())).thenReturn(List.of());

        assertThat(service().getSettingsSettlements(query(SettlementType.BOTH))).isEmpty();
    }

    @Test
    void orderingDetail_exposesVendorFeeAndDiscount() {
        Company ordering = company(2L, CompanyType.ORDERING, OrderingFeeDiscountType.FIXED, 1_000L);
        OrderSettlementRaw raw = new OrderSettlementRaw(
                1L, "DF-1", 5L, "상품", "장소", "주문자", "2026-11-01T10:00:00",
                50_000L, 0L, 3_000L, 0L);
        when(settlementQueryPort.findDeliveredOrdersByOrderingCompany(2L, "2026-11-01", "2026-11-30")).thenReturn(List.of(raw));
        when(companyRepository.findAllByIdIn(anyList())).thenReturn(List.of());
        when(companyRepository.findById(2L)).thenReturn(Optional.of(ordering));

        SettlementOrderResult r = service().getSettingsSettlementDetail(2L, query(SettlementType.ORDERING)).get(0);

        assertThat(r.vendorFee()).isEqualTo(3_000L);
        assertThat(r.orderingDiscountAmount()).isEqualTo(1_000L);
        assertThat(r.settlementAmount()).isEqualTo(49_000L);
    }
}
