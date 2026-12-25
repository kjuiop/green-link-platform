package com.greenlink.shop.adapter.out.persistence.order;

import com.greenlink.shopcore.domain.customer.model.CashReceiptType;
import com.greenlink.shopcore.domain.order.model.DeliveryTimeType;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderPayment;
import com.greenlink.shopcore.domain.order.model.OnurimHandOff;
import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.PaymentTerms;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import org.hibernate.annotations.BatchSize;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "shop_orders",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_shop_orders_brand_order_no", columnNames = {"brand_id", "order_no"}),
        @UniqueConstraint(name = "uk_shop_orders_payment_key", columnNames = "payment_key"),
        @UniqueConstraint(name = "uk_shop_orders_brand_idempotency", columnNames = {"brand_id", "idempotency_key"})
    },
    indexes = {
        @Index(name = "idx_shop_orders_status_expires", columnList = "status, expires_at"),
        @Index(name = "idx_shop_orders_status_next_attempt", columnList = "status, next_attempt_at"),
        @Index(name = "idx_shop_orders_company", columnList = "company_id, created_at"),
        @Index(name = "idx_shop_orders_brand_created", columnList = "brand_id, created_at"),
        @Index(name = "idx_shop_orders_customer_created", columnList = "customer_id, created_at"),
        @Index(name = "idx_shop_orders_brand_status_delivery", columnList = "brand_id, order_status, delivery_at")
    })
public class ShopOrderJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_no", nullable = false, length = 30)
    private String orderNo;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    // MySQL ENUM 으로 만들어지면 상태를 추가할 때마다 컬럼을 바꿔야 해서 VARCHAR 로 고정 (온우림 엔티티와 같은 방식)
    @Column(nullable = false, length = 20, columnDefinition = "VARCHAR(20) NOT NULL")
    private ShopOrderStatus status;

    /** 고객(shop_customers.id). 고객 기능 전 주문은 백필 SQL 로 채운다 */
    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "orderer_name", nullable = false, length = 50)
    private String ordererName;

    @Column(name = "orderer_phone", nullable = false, length = 20)
    private String ordererPhone;

    @Column(name = "receiver_name", nullable = false, length = 50)
    private String receiverName;

    /** 받는 분 휴대폰은 선택. 기존 NOT NULL 컬럼을 그대로 쓰려고 없으면 빈 문자열로 저장한다(도메인은 null). */
    @Column(name = "receiver_phone", nullable = false, length = 20)
    private String receiverPhone;

    @Column(name = "delivery_address", nullable = false, length = 200)
    private String deliveryAddress;

    @Column(name = "delivery_address_detail", length = 200)
    private String deliveryAddressDetail;

    @Column(name = "delivery_at", nullable = false)
    private LocalDateTime deliveryAt;

    @Column(name = "ribbon_left", length = 100)
    private String ribbonLeft;

    @Column(name = "ribbon_right", length = 100)
    private String ribbonRight;

    @Column(name = "place_name", length = 100)
    private String placeName;

    @Column(length = 20)
    private String sido;

    @Column(length = 30)
    private String sigungu;

    @Column(name = "event_kind", length = 20)
    private String eventKind;

    @Column(length = 500)
    private String memo;

    @Column(name = "total_amount", nullable = false)
    private long totalAmount;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "payment_provider", length = 20)
    private String paymentProvider;

    @Column(name = "payment_key", length = 200)
    private String paymentKey;

    @Column(name = "payment_method", length = 30)
    private String paymentMethod;

    @Column(name = "paid_amount")
    private Long paidAmount;

    @Column(name = "payment_approved_at")
    private LocalDateTime paymentApprovedAt;

    @Column(name = "onurim_order_id")
    private Long onurimOrderId;

    @Column(name = "onurim_order_number", length = 50)
    private String onurimOrderNumber;

    /** 지금 연결된 온우림 주문 참조번호(#1109). null 이면 주문번호 — 온우림 취소 후 다시 발주하면 주문번호-2… */
    @Column(name = "onurim_ref", length = 100)
    private String onurimRef;

    /** 온우림 발주 금액(원가 #1111). 기존 주문 null */
    @Column(name = "onurim_amount")
    private Long onurimAmount;

    @Column(name = "order_attempts", nullable = false, columnDefinition = "INT DEFAULT 0")
    private int orderAttempts;

    @Column(name = "next_attempt_at")
    private LocalDateTime nextAttemptAt;

    @Column(name = "order_fail_reason", length = 200)
    private String orderFailReason;

    @Column(name = "onurim_status", length = 20)
    private String onurimStatus;

    @Column(name = "onurim_accepted_at")
    private LocalDateTime onurimAcceptedAt;

    @Column(name = "onurim_completed_at")
    private LocalDateTime onurimCompletedAt;

    @Column(name = "onurim_checked_at")
    private LocalDateTime onurimCheckedAt;

    /** 온우림 주문의 현재 수주사 이름(#1070, 거절 후 바뀔 수 있음) */
    @Column(name = "onurim_vendor_name", length = 100)
    private String onurimVendorName;

    /** 결제 기한(AI flower). 직원 접수 주문은 null — 기존 NOT NULL 은 backend/sql/1079 로 푼다 */
    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /** 접수 경로. 컬럼 추가 시 기존 행은 기본값 AI_FLOWER */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "VARCHAR(20) NOT NULL DEFAULT 'AI_FLOWER'")
    private OrderChannel channel = OrderChannel.AI_FLOWER;

    /** 고객 주문 상태(직원 축). 기존 행은 기본값 RECEIVED 후 SQL 1079 로 만료→취소, 배송완료→완료 */
    @Enumerated(EnumType.STRING)
    @Column(name = "order_status", nullable = false, length = 20,
        columnDefinition = "VARCHAR(20) NOT NULL DEFAULT 'RECEIVED'")
    private ShopCustomerOrderStatus orderStatus = ShopCustomerOrderStatus.RECEIVED;

    @Column(name = "received_by_admin_id")
    private Long receivedByAdminId;

    @Column(name = "received_by_name", length = 50)
    private String receivedByName;

    @Column(name = "event_at")
    private LocalDateTime eventAt;

    @Column(name = "card_message", length = 500)
    private String cardMessage;

    @Column(name = "vendor_memo", length = 500)
    private String vendorMemo;

    @Column(name = "internal_memo", length = 1000)
    private String internalMemo;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_terms", length = 20)
    private PaymentTerms paymentTerms;

    /** 배송시간 형식(#1152). null = 까지(이전 주문·AI flower) */
    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_time_type", length = 20)
    private DeliveryTimeType deliveryTimeType;

    @Column(name = "delivery_time_custom", length = 100)
    private String deliveryTimeCustom;

    @Enumerated(EnumType.STRING)
    @Column(name = "cash_receipt_type", length = 20)
    private CashReceiptType cashReceiptType;

    @Column(name = "cash_receipt_number", length = 20)
    private String cashReceiptNumber;

    @Column(name = "adjustment_amount", nullable = false, columnDefinition = "BIGINT NOT NULL DEFAULT 0")
    private long adjustmentAmount;

    @Column(name = "adjustment_reason", length = 100)
    private String adjustmentReason;

    @Column(name = "idempotency_key", length = 64)
    private String idempotencyKey;

    @Column(name = "checked_at")
    private LocalDateTime checkedAt;

    @Column(name = "checked_by_name", length = 50)
    private String checkedByName;

    @Version
    @Column(nullable = false, columnDefinition = "BIGINT DEFAULT 0")
    private Long version;

    @BatchSize(size = 100)
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<ShopOrderItemJpaEntity> items = new ArrayList<>();

    protected ShopOrderJpaEntity() {}

    static ShopOrderJpaEntity from(ShopOrder o) {
        ShopOrderJpaEntity e = new ShopOrderJpaEntity();
        e.id = o.getId();
        e.version = o.getVersion();
        e.orderNo = o.getOrderNo();
        e.brandId = o.getBrandId();
        e.companyId = o.getCompanyId();
        e.createdAt = o.getCreatedAt();
        e.apply(o);
        return e;
    }

    /** 기존 행에 도메인 상태를 반영한다. 품목은 접수 이후 바뀌지 않으므로 새 주문일 때만 만든다. */
    void apply(ShopOrder o) {
        ShopOrderDetails d = o.getDetails();
        this.status = o.getStatus();
        // 고객 기능 전 주문(null)은 덮어쓰지 않는다. 직원 수정(#1093)·연결 해제(#1144)는 고객 null 까지 반영
        if (o.getCustomerId() != null || o.isRevised() || o.isCustomerUnlinked()) {
            this.customerId = o.getCustomerId();
        }
        this.ordererName = d.ordererName();
        this.ordererPhone = d.ordererPhone();
        this.receiverName = d.receiverName();
        this.receiverPhone = d.receiverPhone() == null ? "" : d.receiverPhone();
        // 직원 접수는 장소명만 있고 주소가 없을 수 있다 — 컬럼이 NOT NULL 이라 빈 문자열로(받는 분 휴대폰과 같은 방식)
        this.deliveryAddress = d.deliveryAddress() == null ? "" : d.deliveryAddress();
        this.deliveryAddressDetail = d.deliveryAddressDetail();
        this.deliveryAt = d.deliveryAt();
        this.ribbonLeft = d.ribbonLeft();
        this.ribbonRight = d.ribbonRight();
        this.placeName = d.placeName();
        this.sido = d.sido();
        this.sigungu = d.sigungu();
        this.eventKind = d.eventKind();
        this.memo = d.memo();
        this.totalAmount = o.getTotalAmount();
        this.expiresAt = o.getExpiresAt();
        ShopOrderIntake in = o.getIntake();
        this.channel = in.channel();
        this.receivedByAdminId = in.receivedByAdminId();
        this.receivedByName = in.receivedByName();
        this.eventAt = in.eventAt();
        this.cardMessage = in.cardMessage();
        this.vendorMemo = in.vendorMemo();
        this.internalMemo = in.internalMemo();
        this.paymentTerms = in.paymentTerms();
        this.deliveryTimeType = in.deliveryTimeType();
        this.deliveryTimeCustom = in.deliveryTimeCustom();
        this.cashReceiptType = in.cashReceiptType();
        this.cashReceiptNumber = in.cashReceiptNumber();
        this.adjustmentAmount = in.adjustmentAmount();
        this.adjustmentReason = in.adjustmentReason();
        this.idempotencyKey = in.idempotencyKey();
        this.orderStatus = o.getOrderStatus();
        this.checkedAt = o.getCheckedAt();
        this.checkedByName = o.getCheckedByName();
        OnurimHandOff h = o.getHandOff();
        this.paidAt = h.paidAt();
        this.onurimOrderId = h.onurimOrderId();
        this.onurimOrderNumber = h.onurimOrderNumber();
        this.onurimRef = o.getOnurimRef().equals(o.getOrderNo()) ? null : o.getOnurimRef();
        this.onurimAmount = o.getOnurimAmount();
        this.orderAttempts = h.attempts();
        this.nextAttemptAt = h.nextAttemptAt();
        this.orderFailReason = h.failReason();
        ShopOrderPayment pay = o.getPayment();
        if (pay != null) {
            this.paymentProvider = pay.provider();
            this.paymentKey = pay.paymentKey();
            this.paymentMethod = pay.method();
            this.paidAmount = pay.amount();
            this.paymentApprovedAt = pay.approvedAt();
        }
        OnurimProgress p = o.getProgress();
        this.onurimStatus = p.status();
        this.onurimAcceptedAt = p.acceptedAt();
        this.onurimCompletedAt = p.completedAt();
        this.onurimCheckedAt = p.checkedAt();
        this.onurimVendorName = p.vendorName();
        if (this.id == null && this.items.isEmpty()) {
            o.getItems().forEach(i -> this.items.add(ShopOrderItemJpaEntity.from(this, i)));
        } else if (o.isItemsReplaced()) {
            // 직원 수정(#1093)·발주 확정 때 온우림 상품 매핑(#1107): 상품 줄 통째 교체 — orphanRemoval 로 기존 행 삭제
            this.items.clear();
            o.getItems().forEach(i -> this.items.add(ShopOrderItemJpaEntity.from(this, i)));
        }
    }

    ShopOrder toDomain() {
        return ShopOrder.restore(id, version, orderNo, brandId, companyId, status,
            new ShopOrderDetails(ordererName, ordererPhone, receiverName,
                receiverPhone == null || receiverPhone.isEmpty() ? null : receiverPhone,
                deliveryAddress == null || deliveryAddress.isEmpty() ? null : deliveryAddress, deliveryAddressDetail, deliveryAt, ribbonLeft, ribbonRight,
                placeName, sido, sigungu, eventKind, memo),
            totalAmount, expiresAt, createdAt,
            items.stream().map(ShopOrderItemJpaEntity::toDomain).toList())
            .withHandOff(new OnurimHandOff(paidAt, onurimOrderId, onurimOrderNumber, orderAttempts, nextAttemptAt,
                orderFailReason))
            .withProgress(new OnurimProgress(onurimStatus, onurimAcceptedAt, onurimCompletedAt, onurimCheckedAt,
                onurimVendorName))
            .withCustomer(customerId)
            .withOnurimRef(onurimRef)
            .withOnurimAmount(onurimAmount)
            .withIntake(new ShopOrderIntake(channel, receivedByAdminId, receivedByName, eventAt, cardMessage, vendorMemo,
                internalMemo, paymentTerms, adjustmentAmount, adjustmentReason, idempotencyKey, deliveryTimeType,
                deliveryTimeCustom, cashReceiptType, cashReceiptNumber),
                orderStatus, checkedAt, checkedByName)
            .withPayment(paymentKey == null ? null : new ShopOrderPayment(paymentProvider, paymentKey, paymentMethod,
                paidAmount == null ? totalAmount : paidAmount, paymentApprovedAt));
    }
}
