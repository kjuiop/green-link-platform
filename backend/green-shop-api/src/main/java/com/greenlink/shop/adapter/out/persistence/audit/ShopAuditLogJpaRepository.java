package com.greenlink.shop.adapter.out.persistence.audit;

import com.greenlink.shopcore.domain.audit.model.AuditAction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

interface ShopAuditLogJpaRepository extends JpaRepository<ShopAuditLogJpaEntity, Long> {

    @Query("select l from ShopAuditLogJpaEntity l where (:companyId is null or l.companyId = :companyId)"
        + " and (:from is null or l.at >= :from) and (:to is null or l.at < :to)"
        + " and (:action is null or l.action = :action) and (:actorAdminId is null or l.actorAdminId = :actorAdminId)"
        + " order by l.at desc, l.id desc")
    Page<ShopAuditLogJpaEntity> search(@Param("companyId") Long companyId, @Param("from") LocalDateTime from,
                                       @Param("to") LocalDateTime to, @Param("action") AuditAction action,
                                       @Param("actorAdminId") Long actorAdminId, Pageable pageable);

    java.util.List<ShopAuditLogJpaEntity> findByBrandIdAndTargetTypeAndTargetIdOrderByAtAscIdAsc(
        Long brandId, String targetType, String targetId, Pageable pageable);
}
