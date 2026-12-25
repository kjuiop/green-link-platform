package com.greenlink.shopcore.domain.customer.port;

import com.greenlink.shopcore.domain.customer.model.CustomerContact;

import java.util.List;
import java.util.Optional;

/** 고객 연락처(#1142). 항상 브랜드·고객으로 범위를 좁혀 다른 고객 것을 건드리지 않는다 */
public interface ShopCustomerContactRepository {

    /** 등록 순(id 오름차순) */
    List<CustomerContact> findByCustomer(Long brandId, Long customerId);

    Optional<CustomerContact> findById(Long brandId, Long customerId, Long contactId);

    long countByCustomer(Long brandId, Long customerId);

    CustomerContact save(CustomerContact contact);

    void delete(CustomerContact contact);

    /** 고객을 합칠 때(비회원 → 회원) 연락처를 옮긴다. 옮긴 건수. 호출하는 쪽 트랜잭션 안에서 */
    int moveToCustomer(Long brandId, Long fromCustomerId, Long toCustomerId);
}
