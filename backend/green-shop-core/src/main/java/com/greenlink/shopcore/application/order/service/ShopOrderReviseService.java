package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.dto.ReceiveOrderCommand;
import com.greenlink.shopcore.application.order.usecase.ShopOrderReviseUseCase;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * 주문 수정(#1093). 트랜잭션 없음 — 저장은 {@link ShopOrderReviseWriter} 한 트랜잭션,
 * 커밋 때 나는 버전 충돌(동시에 두 사람이 저장)을 여기서 받아 "다른 관리자가 먼저 수정" 으로 바꾼다.
 */
@Service
public class ShopOrderReviseService implements ShopOrderReviseUseCase {

    private final BrandAccessUseCase brandAccess;
    private final ShopOrderReviseWriter writer;
    private final Clock clock;

    public ShopOrderReviseService(BrandAccessUseCase brandAccess, ShopOrderReviseWriter writer, Clock clock) {
        this.brandAccess = brandAccess;
        this.writer = writer;
        this.clock = clock;
    }

    @Override
    public ShopOrder revise(ManagementActor actor, Long brandId, Long orderId, ReceiveOrderCommand command,
                            Long expectedVersion) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        if (command == null) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INTAKE_INVALID);
        }
        try {
            return writer.revise(brandId, orderId, command, expectedVersion, LocalDateTime.now(clock));
        } catch (OptimisticLockingFailureException e) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_REVISE_CONFLICT);
        }
    }
}
