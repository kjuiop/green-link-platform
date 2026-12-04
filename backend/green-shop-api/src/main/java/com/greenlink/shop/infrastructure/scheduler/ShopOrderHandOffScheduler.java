package com.greenlink.shop.infrastructure.scheduler;

import com.greenlink.shopcore.application.order.usecase.ShopOrderHandOffUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 결제 완료인데 아직 온우림에 못 보낸 주문(연결 실패 등)을 다시 보낸다. 결제 직후 첫 시도는 결제 처리에서 바로 한다. */
@Component
public class ShopOrderHandOffScheduler {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderHandOffScheduler.class);

    private final ShopOrderHandOffUseCase handOffUseCase;

    public ShopOrderHandOffScheduler(ShopOrderHandOffUseCase handOffUseCase) {
        this.handOffUseCase = handOffUseCase;
    }

    @Scheduled(fixedDelayString = "${shop.order.handoff-interval-ms:60000}",
        initialDelayString = "${shop.order.handoff-interval-ms:60000}")
    public void run() {
        try {
            int count = handOffUseCase.handOffDue();
            if (count > 0) {
                log.info("온우림 발주 재시도 {}건", count);
            }
        } catch (RuntimeException e) {
            log.error("온우림 발주 재시도 중 예외가 발생했습니다.", e);
        }
    }
}
