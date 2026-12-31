package com.greenlink.shopcore.domain.customer.port;

import com.greenlink.shopcore.domain.customer.model.CustomerExtras;

import java.util.Collection;
import java.util.Map;

/** 고객 추가 정보(#1220). 없으면 {@link CustomerExtras#EMPTY} */
public interface CustomerExtrasRepository {
    CustomerExtras find(Long customerId);

    /** 고객 여러 명. 저장된 것이 없는 고객은 결과에 없다 */
    Map<Long, CustomerExtras> findAll(Collection<Long> customerIds);

    /** 통째로 바꾼다(보내는 분 목록 포함) */
    void save(Long brandId, Long customerId, CustomerExtras extras);
}
