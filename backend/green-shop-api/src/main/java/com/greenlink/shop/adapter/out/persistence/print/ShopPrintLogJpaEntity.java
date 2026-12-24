package com.greenlink.shop.adapter.out.persistence.print;

import com.greenlink.shopcore.domain.print.model.PrintDocType;
import com.greenlink.shopcore.domain.print.model.PrintLog;
import com.greenlink.shopcore.domain.print.model.PrintStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** 주문 문서 출력 기록(#1125) */
@Entity
@Table(name = "shop_print_logs",
    indexes = @Index(name = "idx_shop_print_log_order", columnList = "brand_id, order_id, doc_type"))
public class ShopPrintLogJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "doc_type", nullable = false, length = 30)
    private PrintDocType docType;

    @Column(name = "template_version", nullable = false, length = 40)
    private String templateVersion;

    @Column(name = "requested_by_admin_id")
    private Long requestedByAdminId;

    @Column(name = "requested_by_name", length = 50)
    private String requestedByName;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PrintStatus status;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "reprint_reason", length = 100)
    private String reprintReason;

    @Column(name = "show_amount", nullable = false)
    private boolean showAmount;

    @Column(name = "ribbon_left", length = 100)
    private String ribbonLeft;

    @Column(name = "ribbon_right", length = 100)
    private String ribbonRight;

    @Column(name = "card_message", length = 500)
    private String cardMessage;

    @Column(name = "applied_to_order", nullable = false)
    private boolean appliedToOrder;

    protected ShopPrintLogJpaEntity() {}

    static ShopPrintLogJpaEntity from(PrintLog p) {
        ShopPrintLogJpaEntity e = new ShopPrintLogJpaEntity();
        e.brandId = p.getBrandId();
        e.orderId = p.getOrderId();
        e.docType = p.getDocType();
        e.templateVersion = p.getTemplateVersion();
        e.requestedByAdminId = p.getRequestedByAdminId();
        e.requestedByName = p.getRequestedByName();
        e.requestedAt = p.getRequestedAt();
        e.reprintReason = p.getReprintReason();
        e.showAmount = p.isShowAmount();
        e.ribbonLeft = p.getRibbonLeft();
        e.ribbonRight = p.getRibbonRight();
        e.cardMessage = p.getCardMessage();
        e.appliedToOrder = p.isAppliedToOrder();
        e.apply(p);
        return e;
    }

    /** 바뀌는 건 상태·처리 시각뿐 */
    void apply(PrintLog p) {
        status = p.getStatus();
        resolvedAt = p.getResolvedAt();
    }

    PrintLog toDomain() {
        return PrintLog.restore(id, brandId, orderId, docType, templateVersion, requestedByAdminId, requestedByName,
            requestedAt, status, resolvedAt, reprintReason, showAmount, ribbonLeft, ribbonRight, cardMessage,
            appliedToOrder);
    }
}
