package com.greenlink.shopcore.application.audit;

import com.greenlink.shopcore.application.audit.dto.AuditLogViewPage;
import com.greenlink.shopcore.application.audit.service.AuditLogQueryService;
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
import com.greenlink.shopcore.domain.member.model.ShopAdminStatus;
import com.greenlink.shopcore.domain.member.port.ShopAdminMemberRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class AuditLogQueryServiceTest {

    private final AuditLogRepository repository = mock(AuditLogRepository.class);
    private final ShopAdminMemberRepository members = mock(ShopAdminMemberRepository.class);
    private final IdentityVerifier identity = mock(IdentityVerifier.class);
    private final AuditLogQueryService service = new AuditLogQueryService(repository, new ManagementGuard(members),
        identity, members);

    private static ShopAdminMember member(long id, long adminId, long companyId, ShopRole role) {
        return ShopAdminMember.of(id, adminId, companyId, role, role, ShopAdminStatus.APPROVED,
            LocalDateTime.of(2026, 12, 1, 9, 0), null, null, null);
    }

    private AuditLogFilter searched() {
        ArgumentCaptor<AuditLogFilter> captor = ArgumentCaptor.forClass(AuditLogFilter.class);
        verify(repository).search(captor.capture(), anyInt(), anyInt());
        return captor.getValue();
    }

    @Test
    void 파트너는_요청한_회사와_상관없이_자기_회사만() {
        given(members.findByAdminId(10L)).willReturn(Optional.of(member(1, 10, 7, ShopRole.PARTNER_ADMIN)));
        given(repository.search(any(), anyInt(), anyInt())).willReturn(new AuditLogPage(List.of(), 0, 0, 50));

        service.list(new ManagementActor(10L, 7L, ShopRole.PARTNER_ADMIN), 8L, null, null, null, null, 0, 50);

        assertThat(searched().companyId()).isEqualTo(7L);
    }

    @Test
    void 슈퍼는_전체_또는_고른_회사_기간은_끝날_포함() {
        given(repository.search(any(), anyInt(), anyInt())).willReturn(new AuditLogPage(List.of(), 0, 0, 50));

        service.list(new ManagementActor(1L, null, ShopRole.SUPER_ADMIN), 8L,
            LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 9), AuditAction.MEMBER_ROLE, 10L, 0, 500);

        AuditLogFilter f = searched();
        assertThat(f.companyId()).isEqualTo(8L);
        assertThat(f.from()).isEqualTo(LocalDateTime.of(2026, 12, 1, 0, 0));
        assertThat(f.to()).isEqualTo(LocalDateTime.of(2026, 12, 10, 0, 0));
        assertThat(f.action()).isEqualTo(AuditAction.MEMBER_ROLE);
        verify(repository).search(any(), eq(0), eq(100));
    }

    @Test
    void 브랜드관리자는_거절() {
        assertThatThrownBy(() -> service.list(new ManagementActor(11L, 7L, ShopRole.BRAND_ADMIN), null, null, null,
            null, null, 0, 50)).isInstanceOf(ShopBusinessException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void 행위자와_대상_관리자_이름을_한_번에_채운다() {
        AuditLog log = new AuditLog(1L, LocalDateTime.of(2026, 12, 9, 10, 0), 1L, ShopRole.SUPER_ADMIN, 7L, null,
            AuditAction.MEMBER_SUSPEND, "MEMBER", "5", "브랜드관리자", null);
        given(repository.search(any(), anyInt(), anyInt())).willReturn(new AuditLogPage(List.of(log), 1, 0, 50));
        given(members.findAllByIds(List.of(5L))).willReturn(List.of(member(5, 20, 7, ShopRole.BRAND_ADMIN)));
        given(identity.getAccounts(List.of(1L, 20L))).willReturn(List.of(
            new AccountProfile(1L, "admin", "운영자", null, false, false, false),
            new AccountProfile(20L, "brand01", "김브랜드", null, false, false, false)));

        AuditLogViewPage page = service.list(new ManagementActor(1L, null, ShopRole.SUPER_ADMIN), null, null, null,
            null, null, 0, 50);

        assertThat(page.items().getFirst().actorName()).isEqualTo("운영자");
        assertThat(page.items().getFirst().targetLabel()).isEqualTo("김브랜드(brand01)");
    }

    @Test
    void 이름_조회가_실패해도_기록은_보여준다() {
        AuditLog log = new AuditLog(1L, LocalDateTime.of(2026, 12, 9, 10, 0), 1L, ShopRole.SUPER_ADMIN, 7L, null,
            AuditAction.MENU_REORDER, "MENU", null, "3개", null);
        given(repository.search(any(), anyInt(), anyInt())).willReturn(new AuditLogPage(List.of(log), 1, 0, 50));
        given(identity.getAccounts(any())).willThrow(new IllegalStateException("down"));

        AuditLogViewPage page = service.list(new ManagementActor(1L, null, ShopRole.SUPER_ADMIN), null, null, null,
            null, null, 0, 50);

        assertThat(page.items()).hasSize(1);
        assertThat(page.items().getFirst().actorName()).isNull();
    }
}
