package com.greenlink.shopcore.application.customer.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 고객 등록·거래처 정보 저장(#1095): 저장과 감사 로그를 한 트랜잭션으로.
 * 서비스와 다른 빈이라 프록시를 거친다(#1053). 외부 호출(수정자 이름)은 서비스가 미리 끝낸다.
 */
@Component
public class ShopCustomerProfileWriter {

    private final ShopCustomerRepository customerRepository;
    private final AuditRecorder audit;

    public ShopCustomerProfileWriter(ShopCustomerRepository customerRepository, AuditRecorder audit) {
        this.customerRepository = customerRepository;
        this.audit = audit;
    }

    /** 전화번호가 이미 있으면 DataIntegrityViolationException(서비스가 SHOP_CUSTOMER_004 로 바꾼다) */
    @Transactional
    public ShopCustomer register(ShopCustomer customer) {
        ShopCustomer saved = customerRepository.register(customer);
        audit.record(AuditEntry.of(AuditAction.CUSTOMER_REGISTER, null, saved.getBrandId(), "CUSTOMER", saved.getId(),
            saved.getName() + " · …" + last4(saved.getPhone()) + " · " + saved.getProfile().segment().label()));
        return saved;
    }

    @Transactional
    public ShopCustomer saveProfile(ShopCustomer customer, List<String> changes) {
        ShopCustomer saved = customerRepository.saveProfile(customer);
        audit.record(AuditEntry.of(AuditAction.CUSTOMER_UPDATE, null, saved.getBrandId(), "CUSTOMER", saved.getId(),
            saved.getName() + " 수정: " + String.join(", ", changes)));
        return saved;
    }

    private static String last4(String phone) {
        return phone.length() <= 4 ? phone : phone.substring(phone.length() - 4);
    }
}
