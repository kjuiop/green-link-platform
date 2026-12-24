package com.greenlink.shopcore.application.ledger.service;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.ledger.usecase.ShopLedgerUseCase;
import com.greenlink.shopcore.domain.deposit.port.ShopDepositRepository;
import com.greenlink.shopcore.domain.ledger.model.MonthlyLedger;
import com.greenlink.shopcore.domain.ledger.model.OrderLedger;
import com.greenlink.shopcore.domain.ledger.port.ShopLedgerRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ShopLedgerService implements ShopLedgerUseCase {

    static final int MAX_SIZE = 100;

    private final ShopLedgerRepository ledgerRepository;
    private final ShopOrderRepository orderRepository;
    private final BrandAccessUseCase brandAccess;
    private final ShopDepositRepository depositRepository;

    public ShopLedgerService(ShopLedgerRepository ledgerRepository, ShopOrderRepository orderRepository,
                             BrandAccessUseCase brandAccess, ShopDepositRepository depositRepository) {
        this.ledgerRepository = ledgerRepository;
        this.orderRepository = orderRepository;
        this.brandAccess = brandAccess;
        this.depositRepository = depositRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public MonthlyLedger monthly(ManagementActor actor, Long brandId, YearMonth month, int page, int size) {
        requireAccess(actor, brandId);
        LocalDateTime from = month.atDay(1).atStartOfDay();
        LocalDateTime to = month.plusMonths(1).atDay(1).atStartOfDay();
        Map<Long, OrderLedger.Totals> inMonth = ledgerRepository.sumByOrder(brandId, from, to);
        long sale = inMonth.values().stream().mapToLong(OrderLedger.Totals::sale).sum();
        long cost = inMonth.values().stream().mapToLong(OrderLedger.Totals::cost).sum();
        Map<Long, OrderLedger.Totals> totals = inMonth.isEmpty() ? Map.of() : ledgerRepository.totalsOf(inMonth.keySet());
        long missing = totals.values().stream().filter(OrderLedger.Totals::costMissing).count();

        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        List<Long> pageIds = inMonth.keySet().stream().sorted(Comparator.reverseOrder())
            .skip((long) Math.max(page, 0) * safeSize).limit(safeSize).toList();
        Map<Long, ShopOrder> orders = pageIds.isEmpty() ? Map.of()
            : orderRepository.findAllByBrandIdAndIdIn(brandId, pageIds).stream()
                .collect(Collectors.toMap(ShopOrder::getId, Function.identity()));
        List<MonthlyLedger.Row> rows = pageIds.stream().filter(orders::containsKey).map(id -> {
            ShopOrder o = orders.get(id);
            OrderLedger.Totals m = inMonth.get(id);
            return new MonthlyLedger.Row(id, o.getOrderNo(), o.getCreatedAt(), o.getDetails().deliveryAt(),
                o.getDetails().ordererName(), o.getOrderStatus().name(), m.sale(), m.cost(),
                totals.getOrDefault(id, OrderLedger.Totals.ZERO));
        }).toList();
        long deposits = depositRepository.sumActiveAmount(brandId, month.atDay(1), month.plusMonths(1).atDay(1));
        return new MonthlyLedger(month, sale, cost, missing, inMonth.size(), rows, deposits);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderLedger.Totals orderTotals(ManagementActor actor, Long brandId, Long orderId) {
        requireAccess(actor, brandId);
        orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        return ledgerRepository.totalsOf(orderId);
    }

    private void requireAccess(ManagementActor actor, Long brandId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
    }
}
