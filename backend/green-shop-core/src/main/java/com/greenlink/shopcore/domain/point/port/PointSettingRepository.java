package com.greenlink.shopcore.domain.point.port;

import com.greenlink.shopcore.domain.point.model.ProductPointSetting;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/** 고객 기본 적립률·자체 상품 적립정책(#1207). 만분율, 고객률 null = 미설정 */
public interface PointSettingRepository {

    Integer customerRate(Long brandId, Long customerId);

    /** 설정한 고객만(미설정은 결과에 없다) */
    Map<Long, Integer> customerRates(Long brandId, Collection<Long> customerIds);

    void saveCustomerRate(Long brandId, Long customerId, Integer rateBp, String adminName, LocalDateTime now);

    /** 브랜드 기본 적립률(#1213) — 고객률 미설정 고객에 쓴다. null = 미설정(0%) */
    Integer brandRate(Long brandId);

    void saveBrandRate(Long brandId, Integer rateBp, String adminName, LocalDateTime now);

    /** 설정한 상품만(없으면 고객률 사용) */
    Map<Long, ProductPointSetting> productSettings(Long brandId, Collection<Long> productIds);

    void saveProductSetting(Long brandId, ProductPointSetting setting, LocalDateTime now);
}
