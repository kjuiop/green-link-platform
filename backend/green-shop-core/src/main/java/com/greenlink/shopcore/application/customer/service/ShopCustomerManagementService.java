package com.greenlink.shopcore.application.customer.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.dto.AuditText;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.customer.dto.CustomerDetailView;
import com.greenlink.shopcore.application.customer.dto.CustomerListView;
import com.greenlink.shopcore.application.customer.dto.CustomerSummary;
import com.greenlink.shopcore.application.customer.usecase.ShopCustomerManagementUseCase;
import com.greenlink.shopcore.domain.customer.model.CustomerOrderStats;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerPage;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerType;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class ShopCustomerManagementService implements ShopCustomerManagementUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopCustomerManagementService.class);
    private static final int MAX_SIZE = 100;
    static final int RECENT_ORDERS = 20;

    private final ShopCustomerRepository customerRepository;
    private final ShopOrderRepository orderRepository;
    private final BrandAccessUseCase brandAccess;
    private final IdentityVerifier identityVerifier;
    private final Clock clock;
    private final AuditRecorder audit;

    public ShopCustomerManagementService(ShopCustomerRepository customerRepository, ShopOrderRepository orderRepository,
                                         BrandAccessUseCase brandAccess, IdentityVerifier identityVerifier, Clock clock,
                                         AuditRecorder audit) {
        this.audit = audit;
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
        this.brandAccess = brandAccess;
        this.identityVerifier = identityVerifier;
        this.clock = clock;
    }

    @Override
    public CustomerListView list(ManagementActor actor, Long brandId, String keyword, ShopCustomerType type,
                                 int page, int size) {
        requireAccess(actor, brandId);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        ShopCustomerPage found = customerRepository.search(brandId, keyword, type, safePage, safeSize);
        List<Long> ids = found.items().stream().map(ShopCustomer::getId).toList();
        Map<Long, CustomerOrderStats> stats = ids.isEmpty() ? Map.of()
            : orderRepository.statsByCustomer(ids, ShopOrderStatus.PAID_STATUSES);
        return new CustomerListView(
            found.items().stream()
                .map(c -> new CustomerSummary(c, stats.getOrDefault(c.getId(), CustomerOrderStats.EMPTY)))
                .toList(),
            found.total(), found.page(), found.size());
    }

    @Override
    public CustomerDetailView get(ManagementActor actor, Long brandId, Long customerId) {
        requireAccess(actor, brandId);
        return detail(find(brandId, customerId));
    }

    /** 트랜잭션 없음: 수정자 이름(온우림 계정)을 먼저 가져오고 메모만 저장한다. */
    @Override
    public CustomerDetailView updateMemo(ManagementActor actor, Long brandId, Long customerId, String memo) {
        requireAccess(actor, brandId);
        ShopCustomer customer = find(brandId, customerId);
        customer.updateMemo(memo, actor.adminId(), adminName(actor.adminId()), LocalDateTime.now(clock));
        ShopCustomer saved = customerRepository.saveMemo(customer);
        audit.record(AuditEntry.of(AuditAction.CUSTOMER_MEMO, null, brandId, "CUSTOMER", customerId,
            AuditText.clip(memo, 30)));
        return detail(saved);
    }

    private CustomerDetailView detail(ShopCustomer customer) {
        CustomerOrderStats stats = orderRepository
            .statsByCustomer(List.of(customer.getId()), ShopOrderStatus.PAID_STATUSES)
            .getOrDefault(customer.getId(), CustomerOrderStats.EMPTY);
        return new CustomerDetailView(customer, stats,
            orderRepository.findRecentByCustomer(customer.getBrandId(), customer.getId(), RECENT_ORDERS));
    }

    private ShopCustomer find(Long brandId, Long customerId) {
        return customerRepository.findByIdAndBrandId(customerId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND));
    }

    private String adminName(Long adminId) {
        try {
            return identityVerifier.getAccount(adminId).name();
        } catch (RuntimeException e) {
            log.warn("메모 수정자 이름 조회 실패, 이름 없이 저장합니다: {}", e.getMessage());
            return null;
        }
    }

    private void requireAccess(ManagementActor actor, Long brandId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
    }
}
