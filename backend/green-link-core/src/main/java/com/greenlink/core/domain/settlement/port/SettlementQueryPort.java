package com.greenlink.core.domain.settlement.port;

import java.util.Collection;
import java.util.List;

public interface SettlementQueryPort {

    List<CompanySettlementRaw> sumByVendorCompany(String fromDate, String toDate);
    List<CompanySettlementRaw> sumByOrderingCompany(String fromDate, String toDate);
    List<OrderingFeeRaw> findVendorFeesByOrderingCompanies(Collection<Long> orderingCompanyIds, String fromDate, String toDate);
    List<OrderSettlementRaw> findDeliveredOrdersByVendorCompany(Long vendorCompanyId, String fromDate, String toDate);
    List<OrderSettlementRaw> findDeliveredOrdersByOrderingCompany(Long orderingCompanyId, String fromDate, String toDate);

    record CompanySettlementRaw(Long companyId, long count, long orderAmountSum, long vendorAmountSum, long vendorFeeSum) {}

    record OrderingFeeRaw(Long orderingCompanyId, long vendorFee) {}

    record OrderSettlementRaw(
            Long orderId,
            String orderNumber,
            Long counterpartCompanyId,
            String productName,
            String placeName,
            String ordererName,
            String completedAt,
            long orderAmount,
            Long extraCost,
            Long vendorFee,
            long adjustAmount
    ) {}
}
