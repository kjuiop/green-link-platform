package com.greenlink.shopcore.application.audit.service;

import com.greenlink.shopcore.application.audit.dto.AuditLogView;
import com.greenlink.shopcore.application.audit.dto.AuditLogViewPage;
import com.greenlink.shopcore.application.audit.usecase.AuditLogQueryUseCase;
import com.greenlink.shopcore.application.auth.dto.AccountProfile;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.common.ManagementGuard;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.audit.model.AuditLog;
import com.greenlink.shopcore.domain.audit.model.AuditLogFilter;
import com.greenlink.shopcore.domain.audit.model.AuditLogPage;
import com.greenlink.shopcore.domain.audit.port.AuditLogRepository;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.member.model.ShopAdminMember;
import com.greenlink.shopcore.domain.member.port.ShopAdminMemberRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** 이름 조회가 온우림 API 라 트랜잭션을 두지 않는다(저장소 조회가 자체 트랜잭션). */
@Service
public class AuditLogQueryService implements AuditLogQueryUseCase {

    static final int MAX_SIZE = 100;
    private static final Logger log = LoggerFactory.getLogger(AuditLogQueryService.class);

    private final AuditLogRepository repository;
    private final ManagementGuard guard;
    private final IdentityVerifier identityVerifier;
    private final ShopAdminMemberRepository memberRepository;

    public AuditLogQueryService(AuditLogRepository repository, ManagementGuard guard, IdentityVerifier identityVerifier,
                                ShopAdminMemberRepository memberRepository) {
        this.repository = repository;
        this.memberRepository = memberRepository;
        this.guard = guard;
        this.identityVerifier = identityVerifier;
    }

    @Override
    public AuditLogViewPage list(ManagementActor actor, Long companyId, LocalDate from, LocalDate to, AuditAction action,
                                 Long actorAdminId, int page, int size) {
        // 슈퍼는 null(전체), 파트너는 DB 기준 자기 회사 — 요청한 companyId 는 무시. 그 외 역할은 여기서 거절
        Long verifiedCompanyId = guard.requireManager(actor);
        Long scope = actor.role() == ShopRole.SUPER_ADMIN ? companyId : verifiedCompanyId;
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        AuditLogPage result = repository.search(new AuditLogFilter(scope,
            from == null ? null : from.atStartOfDay(), to == null ? null : to.plusDays(1).atStartOfDay(),
            action, actorAdminId), safePage, safeSize);
        // 대상이 관리자면 멤버 id → 계정 id 로 바꿔 행위자와 함께 한 번에 이름 조회
        Map<Long, Long> memberAdminIds = memberRepository.findAllByIds(result.items().stream()
                .filter(l -> TARGET_MEMBER.equals(l.targetType()) && l.targetId() != null)
                .map(l -> parseId(l.targetId())).filter(Objects::nonNull).distinct().toList())
            .stream().collect(Collectors.toMap(ShopAdminMember::getId, ShopAdminMember::getAdminId, (a, b) -> a));
        Map<Long, AccountProfile> profiles = profiles(Stream.concat(
            result.items().stream().map(AuditLog::actorAdminId), memberAdminIds.values().stream()).toList());
        return new AuditLogViewPage(result.items().stream().map(l -> {
            AccountProfile p = l.actorAdminId() == null ? null : profiles.get(l.actorAdminId());
            return new AuditLogView(l, p == null ? null : p.loginId(), p == null ? null : p.name(),
                targetLabel(l, memberAdminIds, profiles));
        }).toList(), result.total(), result.page(), result.size());
    }

    private static final String TARGET_MEMBER = "MEMBER";

    private static String targetLabel(AuditLog l, Map<Long, Long> memberAdminIds, Map<Long, AccountProfile> profiles) {
        if (!TARGET_MEMBER.equals(l.targetType()) || l.targetId() == null) {
            return null;
        }
        Long adminId = memberAdminIds.get(parseId(l.targetId()));
        AccountProfile p = adminId == null ? null : profiles.get(adminId);
        return p == null ? null : p.name() + "(" + p.loginId() + ")";
    }

    private static Long parseId(String id) {
        try {
            return Long.valueOf(id);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Map<Long, AccountProfile> profiles(java.util.List<Long> adminIds) {
        var ids = adminIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        try {
            return identityVerifier.getAccounts(ids).stream()
                .collect(Collectors.toMap(AccountProfile::adminId, Function.identity(), (a, b) -> a));
        } catch (RuntimeException e) {
            log.warn("감사 로그 관리자 이름 조회 실패 — 이름 없이 반환: {}", e.getMessage());
            return Map.of();
        }
    }
}
