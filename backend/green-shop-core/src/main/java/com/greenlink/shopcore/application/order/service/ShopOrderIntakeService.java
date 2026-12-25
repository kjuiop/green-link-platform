package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.auth.dto.AccountProfile;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.dto.ReceiveOrderCommand;
import com.greenlink.shopcore.application.order.usecase.ShopOrderIntakeUseCase;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 직원 주문 접수. 트랜잭션 없음 — 담당자 이름은 온우림 계정에서 가져오므로(외부 호출) 먼저 조회하고,
 * 저장은 {@link ShopOrderIntakeWriter#write} 한 트랜잭션에서 한다.
 */
@Service
public class ShopOrderIntakeService implements ShopOrderIntakeUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderIntakeService.class);
    private static final int IDEMPOTENCY_KEY_MAX = 64;

    private final BrandAccessUseCase brandAccess;
    private final ShopBrandRepository brandRepository;
    private final ShopOrderRepository orderRepository;
    private final IdentityVerifier identityVerifier;
    private final ShopOrderIntakeWriter writer;
    private final Clock clock;

    public ShopOrderIntakeService(BrandAccessUseCase brandAccess, ShopBrandRepository brandRepository,
                                  ShopOrderRepository orderRepository, IdentityVerifier identityVerifier,
                                  ShopOrderIntakeWriter writer, Clock clock) {
        this.brandAccess = brandAccess;
        this.brandRepository = brandRepository;
        this.orderRepository = orderRepository;
        this.identityVerifier = identityVerifier;
        this.writer = writer;
        this.clock = clock;
    }

    @Override
    public Result receive(ManagementActor actor, Long brandId, ReceiveOrderCommand command, String idempotencyKey) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        if (command == null) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INTAKE_INVALID);
        }
        String key = normalizeKey(idempotencyKey);
        if (key != null) {
            var existing = orderRepository.findByBrandIdAndIdempotencyKey(brandId, key);
            if (existing.isPresent()) {
                return new Result(existing.get(), false);
            }
        }
        ShopBrand brand = brandRepository.findById(brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));
        ShopOrderIntake intake = new ShopOrderIntake(command.channel(), actor.adminId(), adminName(actor.adminId()),
            null, command.cardMessage(), command.vendorMemo(), command.internalMemo(),
            command.paymentTerms(), command.adjustmentAmount(), command.adjustmentReason(), key,
            command.deliveryTimeType(), command.deliveryTimeCustom(), command.cashReceiptType(), command.cashReceiptNumber());
        try {
            return new Result(writer.write(brand, command, intake, LocalDateTime.now(clock)), true);
        } catch (DataIntegrityViolationException e) {
            // 같은 고유키가 동시에 들어와 한쪽이 먼저 저장했다 → 그 주문을 돌려준다
            if (key != null) {
                var raced = orderRepository.findByBrandIdAndIdempotencyKey(brandId, key);
                if (raced.isPresent()) {
                    return new Result(raced.get(), false);
                }
            }
            throw e;
        }
    }

    private static String normalizeKey(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String key = raw.trim();
        if (key.length() > IDEMPOTENCY_KEY_MAX) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INTAKE_INVALID);
        }
        return key;
    }

    /** 담당자 이름 스냅샷. 조회 실패는 이름 없이 저장(접수를 막지 않는다) */
    private String adminName(Long adminId) {
        if (adminId == null) {
            return null;
        }
        try {
            return identityVerifier.getAccounts(List.of(adminId)).stream().findFirst()
                .map(AccountProfile::name).orElse(null);
        } catch (RuntimeException e) {
            log.warn("주문 접수 담당자 이름 조회 실패 — 이름 없이 저장: adminId={}, {}", adminId, e.getMessage());
            return null;
        }
    }
}
