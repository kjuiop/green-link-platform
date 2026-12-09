package com.greenlink.shop.adapter.out.persistence.order;

import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderPayment;
import com.greenlink.shopcore.domain.order.model.OnurimHandOff;
import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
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
        @UniqueConstraint(name = "uk_shop_orders_payment_key", columnNames = "payment_key")
    },
    indexes = {
        @Index(name = "idx_shop_orders_status_expires", columnList = "status, expires_at"),
        @Index(name = "idx_shop_orders_status_next_attempt", columnList = "status, next_attempt_at"),
        @Index(name = "idx_shop_orders_company", columnList = "company_id, created_at"),
        @Index(name = "idx_shop_orders_brand_created", columnList = "brand_id, created_at"),
        @Index(name = "idx_shop_orders_customer_created", columnList = "customer_id, created_at")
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

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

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
        if (o.getCustomerId() != null) {
            this.customerId = o.getCustomerId();
        }
        this.ordererName = d.ordererName();
        this.ordererPhone = d.ordererPhone();
        this.receiverName = d.receiverName();
        this.receiverPhone = d.receiverPhone() == null ? "" : d.receiverPhone();
        this.deliveryAddress = d.deliveryAddress();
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
        OnurimHandOff h = o.getHandOff();
        this.paidAt = h.paidAt();
        this.onurimOrderId = h.onurimOrderId();
        this.onurimOrderNumber = h.onurimOrderNumber();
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
        }
    }

    ShopOrder toDomain() {
        return ShopOrder.restore(id, version, orderNo, brandId, companyId, status,
            new ShopOrderDetails(ordererName, ordererPhone, receiverName,
                receiverPhone == null || receiverPhone.isEmpty() ? null : receiverPhone,
                deliveryAddress, deliveryAddressDetail, deliveryAt, ribbonLeft, ribbonRight,
                placeName, sido, sigungu, eventKind, memo),
            totalAmount, expiresAt, createdAt,
            items.stream().map(ShopOrderItemJpaEntity::toDomain).toList())
            .withHandOff(new OnurimHandOff(paidAt, onurimOrderId, onurimOrderNumber, orderAttempts, nextAttemptAt,
                orderFailReason))
            .withProgress(new OnurimProgress(onurimStatus, onurimAcceptedAt, onurimCompletedAt, onurimCheckedAt,
                onurimVendorName))
            .withCustomer(customerId)
            .withPayment(paymentKey == null ? null : new ShopOrderPayment(paymentProvider, paymentKey, paymentMethod,
                paidAmount == null ? totalAmount : paidAmount, paymentApprovedAt));
    }
}
