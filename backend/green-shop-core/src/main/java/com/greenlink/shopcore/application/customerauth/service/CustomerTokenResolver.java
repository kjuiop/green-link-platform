package com.greenlink.shopcore.application.customerauth.service;

import com.greenlink.shopcore.application.customerauth.dto.CustomerToken;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * 회원 토큰 → 회원. 경로 브랜드와 토큰 브랜드가 같고, 회원이며, 지금 계정으로 가입한 뒤 발급된 토큰이어야 한다
 * (탈퇴 후 같은 번호로 재가입하면 같은 고객 id 라 탈퇴 전 토큰이 되살아나지 않게). 아니면 CUSTOMER_UNAUTHORIZED.
 */
@Component
public class CustomerTokenResolver {

    private final ShopBrandRepository brandRepository;
    private final ShopCustomerRepository customerRepository;
    private final Clock clock;

    public CustomerTokenResolver(ShopBrandRepository brandRepository, ShopCustomerRepository customerRepository,
                                 Clock clock) {
        this.brandRepository = brandRepository;
        this.customerRepository = customerRepository;
        this.clock = clock;
    }

    public ShopCustomer resolve(String slug, CustomerToken token) {
        String normalized = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
        ShopBrand brand = brandRepository.findBySlug(normalized)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));
        if (token == null || token.customerId() == null || !brand.getId().equals(token.brandId())) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_UNAUTHORIZED);
        }
        LocalDateTime issuedAt = token.issuedAt() == null ? null : LocalDateTime.ofInstant(token.issuedAt(), clock.getZone());
        return customerRepository.findByIdAndBrandId(token.customerId(), brand.getId())
            .filter(c -> c.acceptsToken(issuedAt))
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_UNAUTHORIZED));
    }
}
