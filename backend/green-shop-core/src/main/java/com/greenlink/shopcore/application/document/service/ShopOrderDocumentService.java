package com.greenlink.shopcore.application.document.service;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.document.dto.OrderDocumentView;
import com.greenlink.shopcore.application.document.usecase.ShopOrderDocumentUseCase;
import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.BrandBusinessInfoRepository;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.deposit.model.OrderAllocation;
import com.greenlink.shopcore.domain.deposit.port.ShopDepositRepository;
import com.greenlink.shopcore.domain.ledger.port.ShopLedgerRepository;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/** 거래명세표·간이영수증 내용(#1129). 읽기만 — 외부 호출 없음. 출력 기록은 출력 API(#1125)가 따로 남긴다. */
@Service
public class ShopOrderDocumentService implements ShopOrderDocumentUseCase {

    private final BrandAccessUseCase brandAccess;
    private final ShopOrderRepository orderRepository;
    private final ShopBrandRepository brandRepository;
    private final BrandBusinessInfoRepository businessInfoRepository;
    private final ShopCustomerRepository customerRepository;
    private final ShopLedgerRepository ledgerRepository;
    private final ShopDepositRepository depositRepository;
    private final Clock clock;

    public ShopOrderDocumentService(BrandAccessUseCase brandAccess, ShopOrderRepository orderRepository,
                                    ShopBrandRepository brandRepository,
                                    BrandBusinessInfoRepository businessInfoRepository,
                                    ShopCustomerRepository customerRepository, ShopLedgerRepository ledgerRepository,
                                    ShopDepositRepository depositRepository, Clock clock) {
        this.brandAccess = brandAccess;
        this.orderRepository = orderRepository;
        this.brandRepository = brandRepository;
        this.businessInfoRepository = businessInfoRepository;
        this.customerRepository = customerRepository;
        this.ledgerRepository = ledgerRepository;
        this.depositRepository = depositRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public OrderDocumentView statement(ManagementActor actor, Long brandId, Long orderId) {
        return build(actor, brandId, orderId, false);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderDocumentView simpleReceipt(ManagementActor actor, Long brandId, Long orderId) {
        return build(actor, brandId, orderId, true);
    }

    private OrderDocumentView build(ManagementActor actor, Long brandId, Long orderId, boolean receipt) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        ShopOrder order = orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        if (order.getOrderStatus() == ShopCustomerOrderStatus.CANCELLED) {
            throw new ShopBusinessException(ShopErrorCode.DOCUMENT_ORDER_CANCELLED);
        }
        BrandBusinessInfo supplier = businessInfoRepository.findByBrandId(brandId)
            .filter(s -> !s.isEmpty())
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.DOCUMENT_SUPPLIER_MISSING));

        List<OrderDocumentView.Payment> payments = List.of();
        long paid = 0;
        if (receipt) {
            // 확인된 입금만: 입금 정상이고 배분 해제 안 된 것(취소 입금·해제 배분 제외)
            payments = depositRepository.allocationsOfOrder(orderId).stream()
                .filter(OrderAllocation::active)
                .sorted(Comparator.comparing(OrderAllocation::receivedOn).thenComparing(OrderAllocation::allocationId))
                .map(a -> new OrderDocumentView.Payment(a.receivedOn(), a.method(), a.amount()))
                .toList();
            paid = payments.stream().mapToLong(OrderDocumentView.Payment::amount).sum();
            if (paid <= 0) {
                throw new ShopBusinessException(ShopErrorCode.DOCUMENT_NO_CONFIRMED_DEPOSIT);
            }
        }
        String brandName = brandRepository.findById(brandId).map(ShopBrand::getName).orElse(null);
        return new OrderDocumentView(brandName, supplier, buyer(order, brandId), order.getOrderNo(),
            LocalDate.now(clock), order.getDetails().deliveryAt(), order.getDetails().deliveryPlace(),
            order.getDetails().receiverName(),
            order.getItems().stream().map(i -> new OrderDocumentView.Item(i.getName(), i.getSpec(), i.getQuantity(),
                i.getUnitPrice(), i.getLineAmount())).toList(),
            order.getIntake().adjustmentAmount(), order.getIntake().adjustmentReason(),
            ledgerRepository.totalsOf(orderId).sale(), payments, paid, order.getIntake().timeType(),
            order.getIntake().deliveryTimeCustom());
    }

    /** 연결된 고객(회사 정보 포함), 없으면 주문자 */
    private OrderDocumentView.Buyer buyer(ShopOrder order, Long brandId) {
        if (order.getCustomerId() != null) {
            var customer = customerRepository.findByIdAndBrandId(order.getCustomerId(), brandId);
            if (customer.isPresent()) {
                var c = customer.get();
                return new OrderDocumentView.Buyer(c.getId(), c.getName(), c.getPhone(), c.getProfile());
            }
        }
        return new OrderDocumentView.Buyer(null, order.getDetails().ordererName(), order.getDetails().ordererPhone(),
            null);
    }
}
