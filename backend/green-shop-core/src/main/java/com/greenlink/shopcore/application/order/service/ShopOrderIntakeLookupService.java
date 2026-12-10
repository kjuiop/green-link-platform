package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.dto.IntakeCustomerOption;
import com.greenlink.shopcore.application.order.dto.IntakeProductOption;
import com.greenlink.shopcore.application.order.usecase.ShopOrderIntakeLookupUseCase;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
public class ShopOrderIntakeLookupService implements ShopOrderIntakeLookupUseCase {

    static final int CUSTOMER_LIMIT = 10;
    static final int PRODUCT_LIMIT = 30;
    private static final int KEYWORD_MIN = 2;
    private static final int KEYWORD_MAX = 50;

    private final BrandAccessUseCase brandAccess;
    private final ShopCustomerRepository customerRepository;
    private final BrandSaleSettingRepository saleSettingRepository;

    public ShopOrderIntakeLookupService(BrandAccessUseCase brandAccess, ShopCustomerRepository customerRepository,
                                        BrandSaleSettingRepository saleSettingRepository) {
        this.brandAccess = brandAccess;
        this.customerRepository = customerRepository;
        this.saleSettingRepository = saleSettingRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<IntakeCustomerOption> customers(ManagementActor actor, Long brandId, String keyword) {
        requireAccess(actor, brandId);
        String kw = trim(keyword);
        if (kw.length() < KEYWORD_MIN) {
            return List.of();
        }
        return customerRepository.search(brandId, kw, null, null, 0, CUSTOMER_LIMIT).items().stream()
            .filter(c -> c.getWithdrawnAt() == null)
            .map(c -> new IntakeCustomerOption(c.getId(), c.getName(), c.getPhone(), c.getType().name(),
                c.getLastOrderAt(), c.getProfile().segment().name(), c.getProfile().companyName()))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<IntakeProductOption> products(ManagementActor actor, Long brandId, String keyword) {
        requireAccess(actor, brandId);
        String kw = trim(keyword).toLowerCase(Locale.ROOT);
        return saleSettingRepository.findAllByBrandId(brandId).stream()
            .filter(s -> s.isOnurimEnabled() && !s.isOnurimDeleted())
            .filter(s -> kw.isEmpty() || contains(s.getName(), kw) || contains(s.getCategory(), kw)
                || contains(s.getVendorName(), kw))
            .sorted(Comparator.comparing((BrandSaleSetting s) -> !s.isDisplayYn())
                .thenComparing(BrandSaleSetting::getName, Comparator.nullsLast(Comparator.naturalOrder())))
            .limit(PRODUCT_LIMIT)
            .map(s -> new IntakeProductOption(s.getId(), s.getName(), s.getCategory(), s.getVendorName(),
                s.getSalePrice(), s.getOnurimPrice(), s.isDisplayYn()))
            .toList();
    }

    private void requireAccess(ManagementActor actor, Long brandId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
    }

    private static String trim(String keyword) {
        String kw = keyword == null ? "" : keyword.trim();
        return kw.length() > KEYWORD_MAX ? kw.substring(0, KEYWORD_MAX) : kw;
    }

    private static boolean contains(String value, String kw) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(kw);
    }
}
