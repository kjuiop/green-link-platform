package com.greenlink.shopcore.application.customer.service;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.customer.usecase.ShopCustomerExtrasUseCase;
import com.greenlink.shopcore.domain.customer.model.CustomerExtras;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.CustomerExtrasRepository;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;

import java.util.List;

/** 트랜잭션 없음: 검증을 먼저 끝내고 writer 가 저장+감사를 한 트랜잭션으로(#1053) */
@Service
public class ShopCustomerExtrasService implements ShopCustomerExtrasUseCase {

    private final BrandAccessUseCase brandAccess;
    private final ShopCustomerRepository customerRepository;
    private final CustomerExtrasRepository extrasRepository;
    private final ShopCustomerExtrasWriter writer;

    public ShopCustomerExtrasService(BrandAccessUseCase brandAccess, ShopCustomerRepository customerRepository,
                                     CustomerExtrasRepository extrasRepository, ShopCustomerExtrasWriter writer) {
        this.brandAccess = brandAccess;
        this.customerRepository = customerRepository;
        this.extrasRepository = extrasRepository;
        this.writer = writer;
    }

    @Override
    public CustomerExtras get(ManagementActor actor, Long brandId, Long customerId) {
        requireAccess(actor, brandId);
        find(brandId, customerId);
        return extrasRepository.find(customerId);
    }

    @Override
    public CustomerExtras update(ManagementActor actor, Long brandId, Long customerId, CustomerExtras extras) {
        requireAccess(actor, brandId);
        ShopCustomer customer = find(brandId, customerId);
        CustomerExtras next = (extras == null ? CustomerExtras.EMPTY : extras).normalize();
        CustomerExtras current = extrasRepository.find(customerId);
        List<String> changes = current.changedLabels(next);
        if (changes.isEmpty()) {
            return current;
        }
        writer.save(customer, next, changes, actor.companyId());
        return next;
    }

    private ShopCustomer find(Long brandId, Long customerId) {
        return customerRepository.findByIdAndBrandId(customerId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND));
    }

    private void requireAccess(ManagementActor actor, Long brandId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
    }
}
