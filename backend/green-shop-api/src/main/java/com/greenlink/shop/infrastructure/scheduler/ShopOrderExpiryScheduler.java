package com.greenlink.shop.infrastructure.scheduler;

import com.greenlink.shopcore.application.order.usecase.ShopOrderExpiryUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ShopOrderExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderExpiryScheduler.class);

    private final ShopOrderExpiryUseCase expiryUseCase;

    public ShopOrderExpiryScheduler(ShopOrderExpiryUseCase expiryUseCase) {
        this.expiryUseCase = expiryUseCase;
    }

    @Scheduled(fixedDelayString = "${shop.order.expiry-check-ms:60000}", initialDelayString = "${shop.order.expiry-check-ms:60000}")
    public void run() {
        try {
            int count = expiryUseCase.expireOverdue();
            if (count > 0) {
                log.info("결제 기한이 지난 주문 {}건을 만료 처리했습니다.", count);
            }
        } catch (RuntimeException e) {
            log.error("주문 만료 처리 중 예외가 발생했습니다.", e);
        }
    }
}
