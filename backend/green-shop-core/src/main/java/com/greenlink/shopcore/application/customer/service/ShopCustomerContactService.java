package com.greenlink.shopcore.application.customer.service;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.customer.dto.CustomerContactCommand;
import com.greenlink.shopcore.application.customer.usecase.ShopCustomerContactUseCase;
import com.greenlink.shopcore.domain.customer.model.CustomerContact;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerContactRepository;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 고객 연락처 관리(#1142). 트랜잭션 없음: 권한·고객 확인·검증을 먼저 하고 저장+감사는 writer 가 한 트랜잭션으로.
 * 다른 고객·브랜드의 연락처는 찾지 못한 것으로 본다(SHOP_CUSTOMER_007).
 */
@Service
public class ShopCustomerContactService implements ShopCustomerContactUseCase {

    private final ShopCustomerRepository customerRepository;
    private final ShopCustomerContactRepository contactRepository;
    private final ShopCustomerContactWriter writer;
    private final BrandAccessUseCase brandAccess;
    private final Clock clock;

    public ShopCustomerContactService(ShopCustomerRepository customerRepository,
                                      ShopCustomerContactRepository contactRepository,
                                      ShopCustomerContactWriter writer, BrandAccessUseCase brandAccess, Clock clock) {
        this.customerRepository = customerRepository;
        this.contactRepository = contactRepository;
        this.writer = writer;
        this.brandAccess = brandAccess;
        this.clock = clock;
    }

    @Override
    public List<CustomerContact> list(ManagementActor actor, Long brandId, Long customerId) {
        requireCustomer(actor, brandId, customerId);
        return contactRepository.findByCustomer(brandId, customerId);
    }

    @Override
    public CustomerContact add(ManagementActor actor, Long brandId, Long customerId, CustomerContactCommand command) {
        requireCustomer(actor, brandId, customerId);
        CustomerContact contact = CustomerContact.create(brandId, customerId, command.name(), command.phone(),
            command.memo(), LocalDateTime.now(clock));
        if (contactRepository.countByCustomer(brandId, customerId) >= CustomerContact.LIMIT_PER_CUSTOMER) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_CONTACT_LIMIT);
        }
        return writer.save(contact, "추가");
    }

    @Override
    public CustomerContact update(ManagementActor actor, Long brandId, Long customerId, Long contactId,
                                  CustomerContactCommand command) {
        requireCustomer(actor, brandId, customerId);
        CustomerContact contact = find(brandId, customerId, contactId);
        if (!contact.update(command.name(), command.phone(), command.memo(), LocalDateTime.now(clock))) {
            return contact;
        }
        return writer.save(contact, "수정");
    }

    @Override
    public void delete(ManagementActor actor, Long brandId, Long customerId, Long contactId) {
        requireCustomer(actor, brandId, customerId);
        writer.delete(find(brandId, customerId, contactId));
    }

    private void requireCustomer(ManagementActor actor, Long brandId, Long customerId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        if (customerRepository.findByIdAndBrandId(customerId, brandId).isEmpty()) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND);
        }
    }

    private CustomerContact find(Long brandId, Long customerId, Long contactId) {
        return contactRepository.findById(brandId, customerId, contactId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_CONTACT_NOT_FOUND));
    }
}
