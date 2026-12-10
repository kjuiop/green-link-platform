package com.greenlink.shopcore.application.customer.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.dto.AuditText;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.customer.dto.CustomerDetailView;
import com.greenlink.shopcore.application.customer.dto.CustomerDuplicates;
import com.greenlink.shopcore.application.customer.dto.CustomerProfileCommand;
import com.greenlink.shopcore.application.customer.dto.CustomerListView;
import com.greenlink.shopcore.application.customer.dto.CustomerSummary;
import com.greenlink.shopcore.application.customer.usecase.ShopCustomerManagementUseCase;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.customer.model.CustomerOrderStats;
import com.greenlink.shopcore.domain.customer.model.CustomerPhone;
import com.greenlink.shopcore.domain.customer.model.CustomerProfile;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerPage;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerType;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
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
    static final int DUPLICATE_LIMIT = 5;

    private final ShopCustomerRepository customerRepository;
    private final ShopOrderRepository orderRepository;
    private final BrandAccessUseCase brandAccess;
    private final IdentityVerifier identityVerifier;
    private final Clock clock;
    private final AuditRecorder audit;
    private final ShopBrandRepository brandRepository;
    private final ShopCustomerProfileWriter profileWriter;

    @SuppressWarnings("java:S107")
    public ShopCustomerManagementService(ShopCustomerRepository customerRepository, ShopOrderRepository orderRepository,
                                         BrandAccessUseCase brandAccess, IdentityVerifier identityVerifier, Clock clock,
                                         AuditRecorder audit, ShopBrandRepository brandRepository,
                                         ShopCustomerProfileWriter profileWriter) {
        this.audit = audit;
        this.brandRepository = brandRepository;
        this.profileWriter = profileWriter;
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
        this.brandAccess = brandAccess;
        this.identityVerifier = identityVerifier;
        this.clock = clock;
    }

    @Override
    public CustomerListView list(ManagementActor actor, Long brandId, String keyword, ShopCustomerType type,
                                 ShopCustomerSegment segment, int page, int size) {
        requireAccess(actor, brandId);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        ShopCustomerPage found = customerRepository.search(brandId, keyword, type, segment, safePage, safeSize);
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

    /** 트랜잭션 없음: 검증·등록자 이름(온우림)을 먼저 끝내고 writer 가 저장+감사를 한 트랜잭션으로 */
    @Override
    public CustomerDetailView register(ManagementActor actor, Long brandId, CustomerProfileCommand command) {
        requireAccess(actor, brandId);
        String phone = CustomerPhone.normalize(command.phone());
        CustomerProfile profile = profileOf(command);
        ShopBrand brand = brandRepository.findById(brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));
        if (customerRepository.findByBrandIdAndPhone(brandId, phone).isPresent()) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_PHONE_DUPLICATE);
        }
        ShopCustomer customer = ShopCustomer.registered(brandId, brand.getCompanyId(), phone, command.name(), profile,
            actor.adminId(), adminName(actor.adminId()), LocalDateTime.now(clock));
        try {
            return detail(profileWriter.register(customer));
        } catch (DataIntegrityViolationException e) {
            // 같은 번호를 동시에 등록했거나 그 사이 주문으로 생긴 고객
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_PHONE_DUPLICATE);
        }
    }

    @Override
    public CustomerDetailView updateProfile(ManagementActor actor, Long brandId, Long customerId,
                                            CustomerProfileCommand command) {
        requireAccess(actor, brandId);
        ShopCustomer customer = find(brandId, customerId);
        List<String> changes = customer.updateProfile(command.name(), profileOf(command), actor.adminId(),
            adminName(actor.adminId()), LocalDateTime.now(clock));
        if (changes.isEmpty()) {
            return detail(customer);
        }
        return detail(profileWriter.saveProfile(customer, changes));
    }

    @Override
    public CustomerDuplicates duplicates(ManagementActor actor, Long brandId, String phone, String bizNo) {
        requireAccess(actor, brandId);
        String phoneDigits = phone == null ? "" : phone.replaceAll("\\D", "");
        ShopCustomer samePhone = phoneDigits.isEmpty() ? null
            : customerRepository.findByBrandIdAndPhone(brandId, phoneDigits).orElse(null);
        String bizDigits = bizNo == null ? "" : bizNo.replaceAll("\\D", "");
        List<ShopCustomer> sameBiz = bizDigits.length() != 10 ? List.of()
            : customerRepository.findByBrandIdAndBizNo(brandId, bizDigits, DUPLICATE_LIMIT);
        return new CustomerDuplicates(samePhone, sameBiz);
    }

    private static CustomerProfile profileOf(CustomerProfileCommand command) {
        CustomerProfile p = command.profile() == null ? CustomerProfile.EMPTY : command.profile();
        return p.normalize();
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
            log.warn("수정자 이름 조회 실패, 이름 없이 저장합니다: {}", e.getMessage());
            return null;
        }
    }

    private void requireAccess(ManagementActor actor, Long brandId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
    }
}
