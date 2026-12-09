package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.customer.service.ShopCustomerRegistry;
import com.greenlink.shopcore.application.order.dto.ReceiveOrderCommand;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 직원 접수 주문 저장 — 주문·상품 줄·고객 연결·감사 로그를 한 트랜잭션으로.
 * 관리자 이름 조회(온우림 호출)를 트랜잭션 밖에 두려고 {@link ShopOrderIntakeService} 와 나눴다(같은 객체 안 호출은 트랜잭션이 안 걸린다, #1053).
 */
@Component
public class ShopOrderIntakeWriter {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderIntakeWriter.class);
    private static final int ORDER_NO_RETRY = 5;
    /** 고객(비회원) 자동 등록은 휴대폰 번호일 때만 — 고객은 휴대폰으로 찾는다 */
    private static final Pattern MOBILE = Pattern.compile("^01[016789]\\d{7,8}$");

    private final ShopOrderRepository orderRepository;
    private final BrandSaleSettingRepository saleSettingRepository;
    private final ShopCustomerRepository customerRepository;
    private final ShopCustomerRegistry customerRegistry;
    private final OrderNoGenerator orderNoGenerator;
    private final AuditRecorder audit;

    public ShopOrderIntakeWriter(ShopOrderRepository orderRepository, BrandSaleSettingRepository saleSettingRepository,
                                 ShopCustomerRepository customerRepository, ShopCustomerRegistry customerRegistry,
                                 OrderNoGenerator orderNoGenerator, AuditRecorder audit) {
        this.orderRepository = orderRepository;
        this.saleSettingRepository = saleSettingRepository;
        this.customerRepository = customerRepository;
        this.customerRegistry = customerRegistry;
        this.orderNoGenerator = orderNoGenerator;
        this.audit = audit;
    }

    @Transactional
    public ShopOrder write(ShopBrand brand, ReceiveOrderCommand command, ShopOrderIntake intake, LocalDateTime now) {
        List<ShopOrderItem> items = buildItems(brand.getId(), command.items());
        ShopCustomer chosen = command.customerId() == null ? null
            : customerRepository.findByIdAndBrandId(command.customerId(), brand.getId())
                .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND));
        ShopOrder order = ShopOrder.receive(brand.getId(), brand.getCompanyId(), nextOrderNo(brand.getId(), now),
            command.toDetails(), items, intake, now);
        order.withCustomer(chosen != null ? touch(chosen, now) : recordCustomer(brand, order, now));
        ShopOrder saved = orderRepository.save(order);
        audit.record(AuditEntry.of(AuditAction.ORDER_CREATE, null, brand.getId(), "ORDER", saved.getId(),
            saved.getOrderNo() + " · " + intake.channel().name() + " · " + saved.getDetails().ordererName()
                + " · " + String.format("%,d원", saved.getTotalAmount())));
        return saved;
    }

    private List<ShopOrderItem> buildItems(Long brandId, List<ReceiveOrderCommand.Line> lines) {
        if (lines == null || lines.isEmpty() || lines.size() > ShopOrder.MAX_ITEMS
            || lines.stream().anyMatch(java.util.Objects::isNull)) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
        }
        List<Long> settingIds = lines.stream().filter(l -> !l.isDirect()).map(ReceiveOrderCommand.Line::saleSettingId)
            .distinct().toList();
        // 같은 브랜드 판매 설정만. 노출 여부는 보지 않는다(직원은 숨긴 상품도 접수)
        Map<Long, BrandSaleSetting> settings = settingIds.isEmpty() ? Map.of()
            : saleSettingRepository.findAllByIdInAndBrandId(settingIds, brandId).stream()
                .collect(Collectors.toMap(BrandSaleSetting::getId, Function.identity()));
        List<ShopOrderItem> items = new ArrayList<>();
        for (ReceiveOrderCommand.Line line : lines) {
            if (line.isDirect()) {
                if (line.unitPrice() == null) {
                    throw new ShopBusinessException(ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
                }
                items.add(ShopOrderItem.direct(line.name(), line.spec(), line.quantity(), line.unitPrice()));
                continue;
            }
            BrandSaleSetting setting = settings.get(line.saleSettingId());
            if (setting == null) {
                throw new ShopBusinessException(ShopErrorCode.SALE_SETTING_NOT_FOUND);
            }
            items.add(ShopOrderItem.of(setting, line.quantity(), line.unitPrice()));
        }
        return items;
    }

    /** 고른 고객: 최근 주문 시각만 갱신(이름은 고객 관리에서) */
    private Long touch(ShopCustomer customer, LocalDateTime now) {
        customer.recordOrder(null, now);
        return customerRepository.save(customer).getId();
    }

    /** 고객을 안 골랐으면 휴대폰 번호로 찾거나 비회원으로 만든다. 유선 번호면 고객 없이(고객 거래처는 로드맵 7-6) */
    private Long recordCustomer(ShopBrand brand, ShopOrder order, LocalDateTime now) {
        String phone = order.getDetails().ordererPhone();
        if (!MOBILE.matcher(phone).matches()) {
            return null;
        }
        String name = order.getDetails().ordererName();
        try {
            return customerRegistry.recordOrder(brand.getId(), brand.getCompanyId(), phone, name, now);
        } catch (DataIntegrityViolationException first) {
            try {
                return customerRegistry.recordOrder(brand.getId(), brand.getCompanyId(), phone, name, now);
            } catch (RuntimeException e) {
                log.warn("접수 주문 고객 연결 실패, 고객 없이 저장합니다: brandId={}, {}", brand.getId(), e.getMessage());
                return null;
            }
        }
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
