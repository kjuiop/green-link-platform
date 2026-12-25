package com.greenlink.shopcore.application.customer.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.customer.dto.CustomerContactCommand;
import com.greenlink.shopcore.domain.customer.model.CustomerContact;

import java.util.List;

/** shop-admin 고객 연락처(#1142). 권한은 고객 관리와 같다 */
public interface ShopCustomerContactUseCase {
    List<CustomerContact> list(ManagementActor actor, Long brandId, Long customerId);
    CustomerContact add(ManagementActor actor, Long brandId, Long customerId, CustomerContactCommand command);
    CustomerContact update(ManagementActor actor, Long brandId, Long customerId, Long contactId,
                           CustomerContactCommand command);
    void delete(ManagementActor actor, Long brandId, Long customerId, Long contactId);
}
