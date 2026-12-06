package com.greenlink.shopcore.application.payment.service;

import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import com.greenlink.shopcore.application.payment.dto.PaymentApproval;
import com.greenlink.shopcore.application.payment.dto.PaymentConfig;
import com.greenlink.shopcore.application.payment.port.PaymentGateway;
import com.greenlink.shopcore.application.payment.port.PaymentGatewayException;
import com.greenlink.shopcore.application.payment.usecase.ShopPaymentUseCase;
import com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingQuery;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderPayment;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * 토스 결제 승인. 순서: 주문·금액·기한 확인(틀리면 토스를 부르지 않음 → 돈이 나가지 않음)
 * → 토스 승인(트랜잭션 밖) → 주문 행을 잠그고 결제 완료 기록 → 그사이 만료됐으면 토스 취소(환불).
 * 결제 완료가 되면 기존 발주 스케줄러가 온우림에 발주한다.
 */
@Service
public class ShopPaymentService implements ShopPaymentUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopPaymentService.class);
    private static final int PAYMENT_KEY_MAX = 200;

    private final ShopBrandRepository brandRepository;
    private final ShopOrderRepository orderRepository;
    private final ShopPaymentRecorder recorder;
    private final PaymentGateway gateway;
    private final SiteSettingQuery siteSettings;
    private final SignupRateLimiter rateLimiter;
    private final Clock clock;
    private final boolean testKeysAllowed;

    public ShopPaymentService(ShopBrandRepository brandRepository, ShopOrderRepository orderRepository,
                              ShopPaymentRecorder recorder, PaymentGateway gateway, SiteSettingQuery siteSettings,
                              SignupRateLimiter rateLimiter, Clock clock,
                              @Value("${shop.payment.test-keys-allowed:false}") boolean testKeysAllowed) {
        this.brandRepository = brandRepository;
        this.orderRepository = orderRepository;
        this.recorder = recorder;
        this.gateway = gateway;
        this.siteSettings = siteSettings;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
        this.testKeysAllowed = testKeysAllowed;
    }

    @Override
    public PaymentConfig config(String slug) {
        findBrand(slug);
        return new PaymentConfig(requireUsableKeys());
    }

    /**
     * 결제를 받을 수 있는 키 세트인지 확인하고 클라이언트 키를 돌려준다.
     * 테스트 키 결제는 돈이 나가지 않는데 결제 완료 → 실제 꽃집 발주로 이어지므로,
     * shop.payment.test-keys-allowed 가 아닌 서버(운영)는 live 키일 때만 결제를 받는다.
     */
    private String requireUsableKeys() {
        String clientKey = siteSettings.value(SiteSettingKey.TOSS_CLIENT_KEY).orElse("");
        String secretKey = siteSettings.value(SiteSettingKey.TOSS_SECRET_KEY).orElse("");
        if (clientKey.isBlank() || secretKey.isBlank() || mode(clientKey) != mode(secretKey)) {
            throw new ShopBusinessException(ShopErrorCode.PAYMENT_NOT_CONFIGURED);
        }
        if (!mode(clientKey) && !testKeysAllowed) {
            throw new ShopBusinessException(ShopErrorCode.PAYMENT_NOT_CONFIGURED);
        }
        return clientKey;
    }

    /** 테스트 키(test_)·운영 키(live_)를 섞으면 토스가 거절한다 → 설정 단계에서 막는다 */
    private static boolean mode(String key) {
        return key.startsWith("live_");
    }

    @Override
    public ShopOrder confirm(String slug, String orderNo, String paymentKey, long amount, String clientKey) {
        if (!rateLimiter.tryAcquire(Bucket.PAYMENT_CONFIRM, clientKey)) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_RATE_LIMITED);
        }
        ShopBrand brand = findBrand(slug);
        if (paymentKey == null || paymentKey.isBlank() || paymentKey.length() > PAYMENT_KEY_MAX) {
            throw new ShopBusinessException(ShopErrorCode.PAYMENT_INVALID);
        }
        String normalizedNo = orderNo == null ? "" : orderNo.trim().toUpperCase(Locale.ROOT);
        ShopOrder order = orderRepository.findByBrandIdAndOrderNo(brand.getId(), normalizedNo)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        if (order.isPaidWith(paymentKey)) {
            return order;
        }
        requireUsableKeys();
        if (order.getStatus() != ShopOrderStatus.PAYMENT_PENDING) {
            throw new ShopBusinessException(ShopErrorCode.PAYMENT_ORDER_NOT_PAYABLE);
        }
        if (order.isExpired(LocalDateTime.now(clock))) {
            throw new ShopBusinessException(ShopErrorCode.PAYMENT_EXPIRED);
        }
        if (amount != order.getTotalAmount()) {
            log.warn("payment.amount-mismatch orderNo={} amount={} total={}", normalizedNo, amount, order.getTotalAmount());
            throw new ShopBusinessException(ShopErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }

        PaymentApproval approval;
        try {
            approval = gateway.confirm(paymentKey, order.getOrderNo(), amount);
        } catch (PaymentGatewayException e) {
            log.warn("payment.confirm-failed orderNo={} code={}", normalizedNo, e.code());
            throw new ShopBusinessException(ShopErrorCode.PAYMENT_FAILED, e.customerMessage());
        }
        if (approval.totalAmount() != amount || !order.getOrderNo().equals(approval.orderId())) {
            // 토스가 다른 금액·주문으로 승인했다 → 받지 않고 되돌린다
            cancelQuietly(paymentKey, normalizedNo, "승인 금액·주문 불일치");
            throw new ShopBusinessException(ShopErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }

        ShopOrderPayment payment = new ShopOrderPayment(ShopOrderPayment.TOSS, approval.paymentKey(), approval.method(),
            approval.totalAmount(), approval.approvedAt() == null ? LocalDateTime.now(clock) : approval.approvedAt());
        ShopPaymentRecorder.Outcome outcome = recorder.record(order.getId(), payment, LocalDateTime.now(clock));
        if (!outcome.paid()) {
            // 승인 사이에 결제 기한이 지나 만료됐거나 다른 상태가 됐다 → 돈을 받지 않는다
            cancelQuietly(paymentKey, normalizedNo, "결제 기한 경과");
            throw new ShopBusinessException(ShopErrorCode.PAYMENT_EXPIRED);
        }
        log.info("payment.paid orderNo={} method={}", normalizedNo, approval.method());
        return outcome.order();
    }

    private void cancelQuietly(String paymentKey, String orderNo, String reason) {
        try {
            gateway.cancel(paymentKey, reason);
            log.warn("payment.auto-cancelled orderNo={} reason={}", orderNo, reason);
        } catch (RuntimeException e) {
            // 운영자가 토스 상점관리자에서 직접 취소해야 한다
            log.error("payment.auto-cancel-failed orderNo={} reason={} error={}", orderNo, reason, e.getMessage());
        }
    }

    private ShopBrand findBrand(String slug) {
        String normalized = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
        return brandRepository.findBySlug(normalized)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));
    }
}
