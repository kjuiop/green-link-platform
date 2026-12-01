package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.shopservice.ShopServiceErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/** shop이 대리 발주할 수 있는 발주사 목록. 비어 있으면 모든 발주를 거절한다. */
@Component
public class ShopOrderingCompanyAllowlist {

    private final Set<Long> ids;

    public ShopOrderingCompanyAllowlist(@Value("${shop.service.allowed-ordering-company-ids:}") String raw) {
        this.ids = Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Long::parseLong)
                .collect(Collectors.toUnmodifiableSet());
    }

    public boolean contains(Long companyId) {
        return companyId != null && ids.contains(companyId);
    }

    public void require(Long companyId) {
        if (!contains(companyId)) {
            throw new BusinessException(ShopServiceErrorCode.ORDERING_COMPANY_NOT_ALLOWED);
        }
    }
}
