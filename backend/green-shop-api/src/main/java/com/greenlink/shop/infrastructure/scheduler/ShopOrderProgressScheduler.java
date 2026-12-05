package com.greenlink.shop.infrastructure.scheduler;

import com.greenlink.shopcore.application.order.usecase.ShopOrderProgressUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 운영자 목록이 최신이도록 진행 중인 발주의 온우림 상태를 주기적으로 가져온다. 주문을 열 때도 따로 가져온다. */
@Component
public class ShopOrderProgressScheduler {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderProgressScheduler.class);

    private final ShopOrderProgressUseCase progressUseCase;

    public ShopOrderProgressScheduler(ShopOrderProgressUseCase progressUseCase) {
        this.progressUseCase = progressUseCase;
    }

    @Scheduled(fixedDelayString = "${shop.order.progress-interval-ms:600000}",
        initialDelayString = "${shop.order.progress-interval-ms:600000}")
    public void run() {
        try {
            int count = progressUseCase.refreshDue();
            if (count > 0) {
                log.debug("온우림 진행 상태 {}건 확인", count);
            }
        } catch (RuntimeException e) {
            log.error("온우림 진행 상태 확인 중 예외가 발생했습니다.", e);
        }
    }
}
