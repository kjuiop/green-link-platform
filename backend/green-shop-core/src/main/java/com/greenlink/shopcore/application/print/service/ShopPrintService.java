package com.greenlink.shopcore.application.print.service;

import com.greenlink.shopcore.application.auth.dto.AccountProfile;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.print.dto.PrintRequestCommand;
import com.greenlink.shopcore.application.print.dto.PrintRequested;
import com.greenlink.shopcore.application.print.usecase.ShopPrintUseCase;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.print.model.PrintLog;
import com.greenlink.shopcore.domain.print.port.PrintLogRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 출력 기록(#1125). 요청자 이름은 온우림 조회(외부 호출)라 트랜잭션 밖에서 읽고, 저장은 {@link ShopPrintWriter} 트랜잭션.
 */
@Service
public class ShopPrintService implements ShopPrintUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopPrintService.class);

    private final BrandAccessUseCase brandAccess;
    private final IdentityVerifier identityVerifier;
    private final ShopPrintWriter writer;
    private final PrintLogRepository printRepository;
    private final ShopOrderRepository orderRepository;
    private final Clock clock;

    public ShopPrintService(BrandAccessUseCase brandAccess, IdentityVerifier identityVerifier, ShopPrintWriter writer,
                            PrintLogRepository printRepository, ShopOrderRepository orderRepository, Clock clock) {
        this.brandAccess = brandAccess;
        this.identityVerifier = identityVerifier;
        this.writer = writer;
        this.printRepository = printRepository;
        this.orderRepository = orderRepository;
        this.clock = clock;
    }

    @Override
    public PrintRequested request(ManagementActor actor, Long brandId, Long orderId, PrintRequestCommand command) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        String name = adminName(actor.adminId());
        try {
            return writer.request(brandId, orderId, command, actor.adminId(), name, LocalDateTime.now(clock));
        } catch (OptimisticLockingFailureException e) {
            // 원본 반영 중 다른 사람이 먼저 주문을 고쳤다(T-030)
            throw new ShopBusinessException(ShopErrorCode.ORDER_REVISE_CONFLICT);
        }
    }

    @Override
    public PrintLog resolve(ManagementActor actor, Long brandId, Long orderId, Long printId, boolean printed) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        return writer.resolve(brandId, orderId, printId, printed, actor.adminId(),
            actor.role() == ShopRole.SUPER_ADMIN, LocalDateTime.now(clock));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PrintLog> history(ManagementActor actor, Long brandId, Long orderId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        return printRepository.findAllByBrandIdAndOrderId(brandId, orderId);
    }

    /** 요청자 이름 스냅샷. 조회 실패는 이름 없이 기록(출력을 막지 않는다) */
    private String adminName(Long adminId) {
        if (adminId == null) {
            return null;
        }
        try {
            return identityVerifier.getAccounts(List.of(adminId)).stream().findFirst()
                .map(AccountProfile::name).orElse(null);
        } catch (RuntimeException e) {
            log.warn("출력 요청자 이름 조회 실패 — 이름 없이 기록: adminId={}, {}", adminId, e.getMessage());
            return null;
        }
    }
}
