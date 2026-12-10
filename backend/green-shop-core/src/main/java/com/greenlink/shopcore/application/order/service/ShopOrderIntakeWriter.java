package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.customer.service.ShopCustomerRegistry;
import com.greenlink.shopcore.application.order.dto.DuplicateCandidate;
import com.greenlink.shopcore.application.order.dto.ReceiveOrderCommand;
import com.greenlink.shopcore.application.order.exception.DuplicateOrderSuspectedException;
import com.greenlink.shopcore.domain.order.model.DuplicateOrderRule;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.ownproduct.port.OwnProductRepository;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 직원 접수 주문 저장 — 주문·상품 줄·고객 연결·감사 로그를 한 트랜잭션으로.
 * 관리자 이름 조회(온우림 호출)를 트랜잭션 밖에 두려고 {@link ShopOrderIntakeService} 와 나눴다(같은 객체 안 호출은 트랜잭션이 안 걸린다, #1053).
 */
@Component
public class ShopOrderIntakeWriter {

    private static final int ORDER_NO_RETRY = 5;
    /** 하루 한 브랜드 주문 수 기준 넉넉히. 넘으면 배송 시각 이른 쪽만 본다 */
    static final int SAME_DAY_LIMIT = 300;
    static final int CANDIDATE_LIMIT = 5;

    private final ShopOrderRepository orderRepository;
    private final BrandSaleSettingRepository saleSettingRepository;
    private final ShopCustomerRepository customerRepository;
    private final ShopCustomerRegistry customerRegistry;
    private final OrderNoGenerator orderNoGenerator;
    private final AuditRecorder audit;
    private final OrderWriteSupport support;

    public ShopOrderIntakeWriter(ShopOrderRepository orderRepository, BrandSaleSettingRepository saleSettingRepository,
                                 ShopCustomerRepository customerRepository, ShopCustomerRegistry customerRegistry,
                                 OrderNoGenerator orderNoGenerator, AuditRecorder audit,
                                 OwnProductRepository ownProductRepository) {
        this.orderRepository = orderRepository;
        this.saleSettingRepository = saleSettingRepository;
        this.customerRepository = customerRepository;
        this.customerRegistry = customerRegistry;
        this.orderNoGenerator = orderNoGenerator;
        this.audit = audit;
        this.support = new OrderWriteSupport(saleSettingRepository, customerRepository, customerRegistry,
            ownProductRepository);
    }

    @Transactional
    public ShopOrder write(ShopBrand brand, ReceiveOrderCommand command, ShopOrderIntake intake, LocalDateTime now) {
        List<ShopOrderItem> items = support.buildItems(brand.getId(), command.items(), java.util.Set.of());
        ShopCustomer chosen = command.customerId() == null ? null
            : customerRepository.findByIdAndBrandId(command.customerId(), brand.getId())
                .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND));
        ShopOrder order = ShopOrder.receive(brand.getId(), brand.getCompanyId(), nextOrderNo(brand.getId(), now),
            command.toDetails(), items, intake, now);
        List<DuplicateCandidate> similar = findSimilar(order);
        if (!similar.isEmpty() && !command.duplicateAcknowledged()) {
            throw new DuplicateOrderSuspectedException(similar);
        }
        order.withCustomer(chosen != null ? support.touch(chosen, now) : support.recordCustomer(brand, order, now));
        ShopOrder saved = orderRepository.save(order);
        audit.record(AuditEntry.of(AuditAction.ORDER_CREATE, null, brand.getId(), "ORDER", saved.getId(),
            saved.getOrderNo() + " · " + intake.channel().name() + " · " + saved.getDetails().ordererName()
                + " · " + String.format("%,d원", saved.getTotalAmount())
                + (similar.isEmpty() ? "" : " · 비슷한 주문 "
                    + similar.stream().map(DuplicateCandidate::orderNo).collect(Collectors.joining(", ")) + " 확인 후 접수")));
        return saved;
    }

    /**
     * 같은 브랜드·같은 배송일 주문 중 비슷한 주문(#1083, 규칙은 {@link DuplicateOrderRule}). 일치 항목 많은 순 → 배송 시각 가까운 순 최대 5건.
     * 저장과 같은 트랜잭션에서 읽어 확인과 저장 사이 틈을 줄인다(완전한 잠금은 아님 — 동시에 두 직원이 같은 주문을 넣는 경우는 남는다).
     */
    private List<DuplicateCandidate> findSimilar(ShopOrder order) {
        LocalDateTime day = order.getDetails().deliveryAt().toLocalDate().atStartOfDay();
        DuplicateOrderRule.Subject input = subject(order);
        record Hit(ShopOrder order, List<DuplicateOrderRule.Field> matched) {}
        return orderRepository.findSameDayForDuplicate(order.getBrandId(), day, day.plusDays(1), SAME_DAY_LIMIT).stream()
            .map(o -> new Hit(o, DuplicateOrderRule.match(input, subject(o))))
            .filter(h -> !h.matched().isEmpty())
            .sorted(java.util.Comparator.comparingInt((Hit h) -> -h.matched().size())
                .thenComparingLong(h -> Math.abs(java.time.Duration.between(
                    h.order().getDetails().deliveryAt(), order.getDetails().deliveryAt()).toMinutes())))
            .limit(CANDIDATE_LIMIT)
            .map(h -> candidate(h.order(), h.matched()))
            .toList();
    }

    private static DuplicateOrderRule.Subject subject(ShopOrder o) {
        var d = o.getDetails();
        return new DuplicateOrderRule.Subject(d.ordererPhone(), d.receiverName(), d.receiverPhone(), d.placeName(),
            d.deliveryAddress(),
            o.getItems().stream().map(ShopOrderItem::getSaleSettingId).filter(java.util.Objects::nonNull).toList(),
            o.getItems().stream().map(ShopOrderItem::getName).toList(),
            d.ribbonRight());
    }

    private static DuplicateCandidate candidate(ShopOrder o, List<DuplicateOrderRule.Field> matched) {
        var d = o.getDetails();
        List<ShopOrderItem> its = o.getItems();
        String summary = its.isEmpty() ? "" : its.get(0).getName() + (its.size() > 1 ? " 외 " + (its.size() - 1) + "건" : "");
        return new DuplicateCandidate(o.getId(), o.getOrderNo(), o.getIntake().channel().name(), d.ordererName(),
            d.ordererPhone(), d.receiverName(), d.receiverPhone(), d.placeName(), d.deliveryAddress(), d.deliveryAt(),
            d.ribbonRight(), summary, o.getTotalAmount(),
            matched.stream().sorted().map(Enum::name).toList());
    }

    private String nextOrderNo(Long brandId, LocalDateTime now) {
        for (int i = 0; i < ORDER_NO_RETRY; i++) {
            String candidate = orderNoGenerator.next(now.toLocalDate());
            if (!orderRepository.existsByBrandIdAndOrderNo(brandId, candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("주문번호를 생성하지 못했습니다.");
    }
}
