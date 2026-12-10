package com.greenlink.shop.adapter.out.persistence.audit;

import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.audit.model.AuditLog;
import com.greenlink.shopcore.domain.auth.ShopRole;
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

/** 감사 로그(#1068). 추가만 하고 고치거나 지우지 않는다. */
@Entity
@Table(name = "shop_audit_logs", indexes = {
    @Index(name = "idx_shop_audit_company_at", columnList = "company_id, at"),
    @Index(name = "idx_shop_audit_at", columnList = "at"),
    @Index(name = "idx_shop_audit_target", columnList = "target_type, target_id")
})
public class ShopAuditLogJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime at;

    @Column(name = "actor_admin_id")
    private Long actorAdminId;

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_role", length = 20)
    private ShopRole actorRole;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "brand_id")
    private Long brandId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private AuditAction action;

    @Column(name = "target_type", length = 30)
    private String targetType;

    @Column(name = "target_id", length = 50)
    private String targetId;

    @Column(length = AuditLog.SUMMARY_MAX)
    private String summary;

    @Column(length = 45)
    private String ip;

    protected ShopAuditLogJpaEntity() {}

    static ShopAuditLogJpaEntity from(AuditLog l) {
        ShopAuditLogJpaEntity e = new ShopAuditLogJpaEntity();
        e.at = l.at();
        e.actorAdminId = l.actorAdminId();
        e.actorRole = l.actorRole();
        e.companyId = l.companyId();
        e.brandId = l.brandId();
        e.action = l.action();
        e.targetType = l.targetType();
        e.targetId = l.targetId();
        e.summary = l.summary();
        e.ip = l.ip();
        return e;
    }

    AuditLog toDomain() {
        return new AuditLog(id, at, actorAdminId, actorRole, companyId, brandId, action, targetType, targetId, summary, ip);
    }
}
