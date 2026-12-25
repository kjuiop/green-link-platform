package com.greenlink.shopcore.application.customer.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.customer.model.CustomerContact;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerContactRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 연락처 저장·삭제와 감사 로그를 한 트랜잭션으로(#1142). 서비스와 다른 빈이라 프록시를 거친다(#1053).
 * 감사 로그에는 번호 뒤 4자리만 남긴다.
 */
@Component
public class ShopCustomerContactWriter {

    private final ShopCustomerContactRepository contactRepository;
    private final AuditRecorder audit;

    public ShopCustomerContactWriter(ShopCustomerContactRepository contactRepository, AuditRecorder audit) {
        this.contactRepository = contactRepository;
        this.audit = audit;
    }

    @Transactional
    public CustomerContact save(CustomerContact contact, String action) {
        CustomerContact saved = contactRepository.save(contact);
        record(saved, action);
        return saved;
    }

    @Transactional
    public void delete(CustomerContact contact) {
        contactRepository.delete(contact);
        record(contact, "삭제");
    }

    private void record(CustomerContact c, String action) {
        audit.record(AuditEntry.of(AuditAction.CUSTOMER_CONTACT, null, c.getBrandId(), "CUSTOMER", c.getCustomerId(),
            "연락처 " + action + " · " + c.getName() + " · …" + last4(c.getPhone())));
    }

    private static String last4(String phone) {
        return phone.length() <= 4 ? phone : phone.substring(phone.length() - 4);
    }
}
