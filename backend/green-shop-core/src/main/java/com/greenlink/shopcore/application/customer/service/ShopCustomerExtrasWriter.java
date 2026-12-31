package com.greenlink.shopcore.application.customer.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.customer.model.CustomerExtras;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.CustomerExtrasRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 고객 추가 정보 저장과 감사 로그를 한 트랜잭션으로(#1220). 서비스와 다른 빈이라 프록시를 거친다 */
@Component
public class ShopCustomerExtrasWriter {

    private final CustomerExtrasRepository extrasRepository;
    private final AuditRecorder audit;

    public ShopCustomerExtrasWriter(CustomerExtrasRepository extrasRepository, AuditRecorder audit) {
        this.extrasRepository = extrasRepository;
        this.audit = audit;
    }

    @Transactional
    public void save(ShopCustomer customer, CustomerExtras extras, List<String> changes, Long companyId) {
        extrasRepository.save(customer.getBrandId(), customer.getId(), extras);
        audit.record(AuditEntry.of(AuditAction.CUSTOMER_UPDATE, companyId, customer.getBrandId(), "CUSTOMER",
            customer.getId(), customer.getName() + " 추가 정보 수정: " + String.join(", ", changes)));
    }
}
