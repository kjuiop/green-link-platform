package com.greenlink.shopcore.application.point.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.point.model.PointRate;
import com.greenlink.shopcore.domain.point.model.ProductPointPolicy;
import com.greenlink.shopcore.domain.point.model.ProductPointSetting;
import com.greenlink.shopcore.domain.point.port.PointSettingRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 적립률 저장 + 감사 로그 한 트랜잭션(#1207). 서비스와 다른 빈(#1053) */
@Component
public class ShopPointRateWriter {

    private final PointSettingRepository settingRepository;
    private final AuditRecorder audit;

    public ShopPointRateWriter(PointSettingRepository settingRepository, AuditRecorder audit) {
        this.settingRepository = settingRepository;
        this.audit = audit;
    }

    @Transactional
    public void saveCustomerRate(Long companyId, Long brandId, Long customerId, Integer before, Integer rateBp,
                                 String adminName, LocalDateTime now) {
        settingRepository.saveCustomerRate(brandId, customerId, rateBp, adminName, now);
        audit.record(AuditEntry.of(AuditAction.CUSTOMER_UPDATE, companyId, brandId, "CUSTOMER", customerId,
            "기본 적립률 " + label(before) + " → " + label(rateBp)));
    }

    @Transactional
    public void saveBrandRate(Long companyId, Long brandId, Integer before, Integer rateBp, String adminName,
                              LocalDateTime now) {
        settingRepository.saveBrandRate(brandId, rateBp, adminName, now);
        audit.record(AuditEntry.of(AuditAction.CUSTOMER_UPDATE, companyId, brandId, "BRAND", brandId,
            "브랜드 기본 적립률 " + label(before) + " → " + label(rateBp)));
    }

    @Transactional
    public void saveProductSetting(Long companyId, Long brandId, ProductPointSetting before, ProductPointSetting next,
                                   LocalDateTime now) {
        settingRepository.saveProductSetting(brandId, next, now);
        audit.record(AuditEntry.of(AuditAction.PRODUCT_UPDATE, companyId, brandId, "PRODUCT", next.productId(),
            "적립정책 " + label(before) + " → " + label(next)));
    }

    static String label(Integer bp) {
        return bp == null ? "미설정" : PointRate.toPercent(bp).toPlainString() + "%";
    }

    static String label(ProductPointSetting s) {
        if (s == null || s.policy() == ProductPointPolicy.CUSTOMER_RATE) {
            return "고객률 적용";
        }
        return s.policy() == ProductPointPolicy.EXCLUDED ? "적립 제외(0%)" : label(s.rateBp());
    }
}
