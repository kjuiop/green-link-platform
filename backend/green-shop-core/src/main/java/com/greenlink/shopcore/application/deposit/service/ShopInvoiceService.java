package com.greenlink.shopcore.application.deposit.service;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.deposit.dto.InvoiceView;
import com.greenlink.shopcore.application.deposit.usecase.ShopInvoiceUseCase;
import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.BrandBusinessInfoRepository;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.deposit.port.ShopDepositRepository;
import com.greenlink.shopcore.domain.ledger.model.LedgerEntry;
import com.greenlink.shopcore.domain.ledger.port.ShopLedgerRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 월말 청구서(#1121, T-024) — 읽기 전용. 화면·엑셀이 같은 결과를 쓴다 */
@Service
public class ShopInvoiceService implements ShopInvoiceUseCase {

    private final ShopLedgerRepository ledgerRepository;
    private final ShopDepositRepository depositRepository;
    private final ShopOrderRepository orderRepository;
    private final ShopCustomerRepository customerRepository;
    private final ShopBrandRepository brandRepository;
    private final BrandBusinessInfoRepository businessInfoRepository;
    private final BrandAccessUseCase brandAccess;

    public ShopInvoiceService(ShopLedgerRepository ledgerRepository, ShopDepositRepository depositRepository,
                              ShopOrderRepository orderRepository, ShopCustomerRepository customerRepository,
                              ShopBrandRepository brandRepository, BrandBusinessInfoRepository businessInfoRepository,
                              BrandAccessUseCase brandAccess) {
        this.ledgerRepository = ledgerRepository;
        this.depositRepository = depositRepository;
        this.orderRepository = orderRepository;
        this.customerRepository = customerRepository;
        this.brandRepository = brandRepository;
        this.businessInfoRepository = businessInfoRepository;
        this.brandAccess = brandAccess;
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceView invoice(ManagementActor actor, Long brandId, Long customerId, YearMonth month, Set<Long> orderIds) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        if (month == null) {
            throw new ShopBusinessException(ShopErrorCode.INVOICE_MONTH_INVALID);
        }
        ShopCustomer customer = customerRepository.findByIdAndBrandId(customerId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND));
        ShopBrand brand = brandRepository.findById(brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));
        BrandBusinessInfo supplier = businessInfoRepository.findByBrandId(brandId)
            .orElseGet(() -> BrandBusinessInfo.empty(brandId));

        // 주문별 첫 매출 기록일·매출 합(장부는 기록일 순으로 온다)
        Map<Long, LocalDate> bookedOn = new LinkedHashMap<>();
        Map<Long, Long> sale = new LinkedHashMap<>();
        for (LedgerEntry e : ledgerRepository.customerSales(brandId, customerId)) {
            bookedOn.putIfAbsent(e.orderId(), e.occurredAt().toLocalDate());
            sale.merge(e.orderId(), e.amount(), Long::sum);
        }
        List<Long> ids = bookedOn.entrySet().stream()
            .filter(en -> YearMonth.from(en.getValue()).equals(month))
            .map(Map.Entry::getKey)
            .filter(id -> sale.get(id) > 0)
            .filter(id -> orderIds == null || orderIds.isEmpty() || orderIds.contains(id))
            .toList();

        Map<Long, ShopOrder> orders = ids.isEmpty() ? Map.of()
            : orderRepository.findAllByBrandIdAndIdIn(brandId, ids).stream()
                .collect(Collectors.toMap(ShopOrder::getId, Function.identity()));
        Map<Long, Long> allocated = ids.isEmpty() ? Map.of() : depositRepository.allocatedByOrder(ids);

        List<InvoiceView.Order> lines = new ArrayList<>();
        for (Long id : ids) {
            ShopOrder o = orders.get(id);
            if (o == null) {
                continue;
            }
            long s = sale.get(id);
            long a = allocated.getOrDefault(id, 0L);
            lines.add(new InvoiceView.Order(id, o.getOrderNo(), bookedOn.get(id), o.getDetails().deliveryAt(),
                o.getDetails().deliveryPlace(), o.getDetails().receiverName(),
                o.getItems().stream().map(i -> new InvoiceView.Item(i.getName(), i.getSpec(), i.getQuantity(),
                    i.getUnitPrice(), i.getLineAmount())).toList(),
                o.getIntake().adjustmentAmount(), o.getIntake().adjustmentReason(), s, a, s - a));
        }
        lines.sort(Comparator.comparing(InvoiceView.Order::bookedOn).thenComparing(InvoiceView.Order::orderId));
        long saleTotal = lines.stream().mapToLong(InvoiceView.Order::sale).sum();
        long allocatedTotal = lines.stream().mapToLong(InvoiceView.Order::allocated).sum();
        return new InvoiceView(month, brand.getName(), supplier,
            new InvoiceView.Customer(customer.getId(), customer.getName(), customer.getPhone(), customer.getProfile()),
            lines, saleTotal, allocatedTotal, saleTotal - allocatedTotal);
    }
}
