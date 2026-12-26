package com.greenlink.shop.adapter.out.persistence.statement;

import com.greenlink.shopcore.domain.statement.model.ShopStatement;
import com.greenlink.shopcore.domain.statement.model.StatementStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.LocalDateTime;
import java.time.YearMonth;

/** 월말 거래명세표(#1201). 번호는 브랜드 안에서 유일 */
@Entity
@Table(name = "shop_statements",
    uniqueConstraints = @UniqueConstraint(name = "uk_shop_statements_brand_no", columnNames = {"brand_id", "statement_no"}),
    indexes = {
        @Index(name = "idx_shop_statements_customer_month", columnList = "brand_id, customer_id, statement_month"),
        @Index(name = "idx_shop_statements_brand_month", columnList = "brand_id, statement_month")})
public class ShopStatementJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long version;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    /** YYYY-MM */
    @Column(name = "statement_month", nullable = false, length = 7)
    private String month;

    @Column(name = "statement_no", nullable = false, length = 30)
    private String statementNo;

    @Column(name = "order_count", nullable = false)
    private int orderCount;

    @Column(name = "total_amount", nullable = false)
    private long totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatementStatus status;

    @Column(name = "external_no", length = 100)
    private String externalNo;

    @Column(length = 200)
    private String memo;

    @Column(name = "issued_at", nullable = false)
    private LocalDateTime issuedAt;

    @Column(name = "issued_by_admin_id")
    private Long issuedByAdminId;

    @Column(name = "issued_by_name", length = 50)
    private String issuedByName;

    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;

    @Column(name = "delivered_by_name", length = 50)
    private String deliveredByName;

    @Column(name = "voided_at")
    private LocalDateTime voidedAt;

    @Column(name = "voided_by_name", length = 50)
    private String voidedByName;

    @Column(name = "void_reason", length = 100)
    private String voidReason;

    protected ShopStatementJpaEntity() {}

    static ShopStatementJpaEntity from(ShopStatement s) {
        ShopStatementJpaEntity j = new ShopStatementJpaEntity();
        j.brandId = s.getBrandId();
        j.customerId = s.getCustomerId();
        j.month = s.getMonth().toString();
        j.statementNo = s.getStatementNo();
        j.orderCount = s.getOrderCount();
        j.totalAmount = s.getTotalAmount();
        j.externalNo = s.getExternalNo();
        j.memo = s.getMemo();
        j.issuedAt = s.getIssuedAt();
        j.issuedByAdminId = s.getIssuedByAdminId();
        j.issuedByName = s.getIssuedByName();
        j.apply(s);
        return j;
    }

    /** 바뀌는 것: 상태·전달·취소 */
    void apply(ShopStatement s) {
        status = s.getStatus();
        deliveredAt = s.getDeliveredAt();
        deliveredByName = s.getDeliveredByName();
        voidedAt = s.getVoidedAt();
        voidedByName = s.getVoidedByName();
        voidReason = s.getVoidReason();
    }

    ShopStatement toDomain() {
        return ShopStatement.restore(id, brandId, customerId, YearMonth.parse(month), statementNo, orderCount,
            totalAmount, status, externalNo, memo, issuedAt, issuedByAdminId, issuedByName, deliveredAt,
            deliveredByName, voidedAt, voidedByName, voidReason);
    }
}
