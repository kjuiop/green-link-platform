package com.greenlink.shop.infrastructure.scheduler;

import com.greenlink.shopcore.application.salesetting.dto.SyncSummary;
import com.greenlink.shopcore.application.salesetting.usecase.BrandSaleSettingSyncUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class BrandSaleSettingSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(BrandSaleSettingSyncScheduler.class);

    private final BrandSaleSettingSyncUseCase syncUseCase;
    private final boolean enabled;

    public BrandSaleSettingSyncScheduler(BrandSaleSettingSyncUseCase syncUseCase,
                                         @Value("${shop.catalog-sync.enabled:false}") boolean enabled) {
        this.syncUseCase = syncUseCase;
        this.enabled = enabled;
    }

    @Scheduled(fixedDelayString = "${shop.catalog-sync.interval-ms:600000}",
        initialDelayString = "${shop.catalog-sync.initial-delay-ms:60000}")
    public void run() {
        if (!enabled) {
            return;
        }
        try {
            SyncSummary summary = syncUseCase.syncAll();
            if (!summary.skipped()) {
                log.info("온우림 상품 동기화 완료: 브랜드 {}개, 실패 {}개", summary.brandCount(), summary.failedBrandCount());
            }
        } catch (RuntimeException e) {
            log.error("온우림 상품 동기화 중 예외가 발생했습니다.", e);
        }
    }
}
