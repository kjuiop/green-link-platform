package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.auth.dto.AccountProfile;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.usecase.ShopOrderCheckUseCase;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 주문 확인. 트랜잭션 없음 — 확인자 이름은 온우림 계정에서 가져오므로(외부 호출) 먼저 조회하고,
 * 저장은 {@link ShopOrderCheckWriter#check} 한 트랜잭션에서 한다(같은 객체 안 호출은 트랜잭션이 안 걸린다, #1053).
 */
@Service
public class ShopOrderCheckService implements ShopOrderCheckUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderCheckService.class);

    private final BrandAccessUseCase brandAccess;
    private final IdentityVerifier identityVerifier;
    private final ShopOrderCheckWriter writer;
    private final Clock clock;

    public ShopOrderCheckService(BrandAccessUseCase brandAccess, IdentityVerifier identityVerifier,
                                 ShopOrderCheckWriter writer, Clock clock) {
        this.brandAccess = brandAccess;
        this.identityVerifier = identityVerifier;
        this.writer = writer;
        this.clock = clock;
    }

    @Override
    public ShopOrder check(ManagementActor actor, Long brandId, Long orderId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        return writer.check(brandId, orderId, adminName(actor.adminId()), LocalDateTime.now(clock));
    }

    /** 확인자 이름 스냅샷. 조회 실패는 이름 없이 확인(확인을 막지 않는다) */
    private String adminName(Long adminId) {
        if (adminId == null) {
            return null;
        }
        try {
            return identityVerifier.getAccounts(List.of(adminId)).stream().findFirst()
                .map(AccountProfile::name).orElse(null);
        } catch (RuntimeException e) {
            log.warn("주문 확인자 이름 조회 실패 — 이름 없이 확인: adminId={}, {}", adminId, e.getMessage());
            return null;
        }
    }
}
