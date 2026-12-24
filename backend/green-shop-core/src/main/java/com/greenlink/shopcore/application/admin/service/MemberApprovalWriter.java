package com.greenlink.shopcore.application.admin.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.dto.AuditText;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.brand.port.ShopBrandMemberRepository;
import com.greenlink.shopcore.domain.member.model.ShopAdminMember;
import com.greenlink.shopcore.domain.member.port.ShopAdminMemberRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;

@Component
public class MemberApprovalWriter {

    private final ShopAdminMemberRepository memberRepository;
    private final ShopBrandMemberRepository brandMemberRepository;
    private final AuditRecorder audit;

    public MemberApprovalWriter(ShopAdminMemberRepository memberRepository,
                                ShopBrandMemberRepository brandMemberRepository,
                                AuditRecorder audit) {
        this.memberRepository = memberRepository;
        this.brandMemberRepository = brandMemberRepository;
        this.audit = audit;
    }

    @Transactional
    public void save(ShopAdminMember member, Set<Long> brandIds, LocalDateTime now, AuditEntry entry) {
        memberRepository.save(member);
        brandMemberRepository.replaceAssignments(member.getId(), brandIds, now);
        audit.record(entry);
    }

    @Transactional
    public void saveRoleChange(ShopAdminMember member, boolean unassignBrands, LocalDateTime now, AuditEntry entry) {
        memberRepository.save(member);
        if (unassignBrands) {
            brandMemberRepository.unassignAllByMemberId(member.getId(), now);
        }
        audit.record(entry);
    }

    @Transactional
    public Long saveNew(ShopAdminMember member, Set<Long> brandIds, LocalDateTime now, String loginId) {
        ShopAdminMember saved = memberRepository.save(member);
        brandMemberRepository.replaceAssignments(saved.getId(), brandIds, now);
        audit.record(AuditEntry.of(AuditAction.MEMBER_CREATE, saved.getCompanyId(), null, "MEMBER", saved.getId(),
            loginId + " · " + AuditText.role(saved.getRole())
                + (brandIds.isEmpty() ? "" : " · 브랜드 " + AuditText.ids(brandIds))));
        return saved.getId();
    }
}
