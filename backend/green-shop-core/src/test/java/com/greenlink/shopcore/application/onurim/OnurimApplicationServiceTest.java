package com.greenlink.shopcore.application.onurim;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.common.ManagementGuard;
import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationDetail;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationPage;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import org.mockito.ArgumentCaptor;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationStatus;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplicationView;
import com.greenlink.shopcore.application.onurim.dto.OnurimApplyCommand;
import com.greenlink.shopcore.application.onurim.dto.OnurimCompanyType;
import com.greenlink.shopcore.application.onurim.dto.OnurimDocument;
import com.greenlink.shopcore.application.onurim.dto.OnurimDocumentRequirement;
import com.greenlink.shopcore.application.onurim.port.OnurimApplicationGateway;
import com.greenlink.shopcore.application.onurim.service.OnurimApplicationService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.member.model.ShopAdminMember;
import com.greenlink.shopcore.domain.member.model.ShopAdminStatus;
import com.greenlink.shopcore.domain.member.port.ShopAdminMemberRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class OnurimApplicationServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 26, 10, 0);
    private static final ManagementActor PARTNER = new ManagementActor(50L, 7L, ShopRole.PARTNER_ADMIN);
    private static final ManagementActor SUPER = new ManagementActor(9L, null, ShopRole.SUPER_ADMIN);
    private static final ManagementActor BRAND = new ManagementActor(60L, 7L, ShopRole.BRAND_ADMIN);

    @Mock OnurimApplicationGateway gateway;
    @Mock ShopAdminMemberRepository memberRepository;
    @Mock AuditRecorder audit;

    private OnurimApplicationService service;

    @BeforeEach
    void setUp() {
        service = new OnurimApplicationService(gateway, new ManagementGuard(memberRepository), audit);
    }

    private static OnurimApplyCommand command() {
        return new OnurimApplyCommand(OnurimCompanyType.BOTH, "02-111-2222", "서울시 강남구", null, null, null,
            null, null, null, null, List.of(), null, null);
    }

    private static OnurimApplicationView view(OnurimApplicationStatus status) {
        return new OnurimApplicationView(3L, status, OnurimCompanyType.BOTH, null, null, null, NOW);
    }

    private void approvedPartner(Long adminId, Long companyId) {
        given(memberRepository.findByAdminId(adminId)).willReturn(Optional.of(ShopAdminMember.of(
            1L, adminId, companyId, ShopRole.PARTNER_ADMIN, ShopRole.PARTNER_ADMIN, ShopAdminStatus.APPROVED,
            NOW.minusDays(1), NOW.minusDays(1), null, null)));
    }

    @Test
    void 승인된_파트너_관리자의_신청은_DB_기준_회사로_위임된다() {
        approvedPartner(50L, 7L);
        OnurimApplyCommand cmd = command();
        given(gateway.apply(50L, 7L, cmd)).willReturn(view(OnurimApplicationStatus.PENDING));

        OnurimApplicationView result = service.apply(new ManagementActor(50L, 999L, ShopRole.PARTNER_ADMIN), cmd);

        assertThat(result.status()).isEqualTo(OnurimApplicationStatus.PENDING);
        verify(gateway).apply(50L, 7L, cmd);
    }

    @Test
    void 브랜드_관리자는_신청할_수_없다() {
        assertThatThrownBy(() -> service.apply(new ManagementActor(60L, 7L, ShopRole.BRAND_ADMIN), command()))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ACCESS_MANAGE_FORBIDDEN));
        verifyNoInteractions(gateway);
    }

    @Test
    void 슈퍼관리자는_회사가_없어_신청할_수_없다() {
        assertThatThrownBy(() -> service.apply(new ManagementActor(99L, null, ShopRole.SUPER_ADMIN), command()))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ACCESS_MANAGE_FORBIDDEN));
        verifyNoInteractions(gateway);
    }

    @Test
    void 승인되지_않았거나_강등된_파트너_토큰은_거부한다() {
        given(memberRepository.findByAdminId(50L)).willReturn(Optional.of(ShopAdminMember.of(
            1L, 50L, 7L, ShopRole.BRAND_ADMIN, ShopRole.PARTNER_ADMIN, ShopAdminStatus.APPROVED,
            NOW.minusDays(1), NOW.minusDays(1), null, null)));

        assertThatThrownBy(() -> service.apply(PARTNER, command()))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ACCESS_MANAGE_FORBIDDEN));
        verifyNoInteractions(gateway);
    }

    @Test
    void 상태_조회는_회사의_최신_신청을_돌려준다() {
        approvedPartner(50L, 7L);
        given(gateway.findLatest(7L)).willReturn(Optional.of(view(OnurimApplicationStatus.REJECTED)));

        assertThat(service.getLatest(PARTNER)).get()
            .extracting(OnurimApplicationView::status).isEqualTo(OnurimApplicationStatus.REJECTED);
    }

    @Test
    void 상태_조회도_파트너_관리자만_가능하다() {
        assertThatThrownBy(() -> service.getLatest(new ManagementActor(60L, 7L, ShopRole.BRAND_ADMIN)))
            .isInstanceOf(ShopBusinessException.class);
        verifyNoInteractions(gateway);
    }

    @Test
    void 신청_이력이_없으면_빈_값() {
        approvedPartner(50L, 7L);
        given(gateway.findLatest(7L)).willReturn(Optional.empty());

        assertThat(service.getLatest(PARTNER)).isEmpty();
    }

    @Test
    void 서류가_담긴_신청도_그대로_게이트웨이로_위임된다() {
        approvedPartner(50L, 7L);
        OnurimDocument biz = new OnurimDocument("biz.png", "image/png", new byte[]{1});
        OnurimDocument bank = new OnurimDocument("bank.pdf", "application/pdf", new byte[]{2});
        OnurimApplyCommand cmd = new OnurimApplyCommand(OnurimCompanyType.BOTH, "02-111-2222", "서울시 강남구", null,
            null, null, null, null, null, null, List.of(), biz, bank);
        given(gateway.apply(50L, 7L, cmd)).willReturn(view(OnurimApplicationStatus.PENDING));

        service.apply(PARTNER, cmd);

        verify(gateway).apply(50L, 7L, cmd);
    }

    @Test
    void 서류_필요_여부는_DB_기준_회사로_조회한다() {
        approvedPartner(50L, 7L);
        given(gateway.getDocumentRequirement(50L, 7L)).willReturn(new OnurimDocumentRequirement(true, false));

        OnurimDocumentRequirement result = service.getDocumentRequirement(new ManagementActor(50L, 999L, ShopRole.PARTNER_ADMIN));

        assertThat(result.needsBusinessReg()).isTrue();
        assertThat(result.needsBankBook()).isFalse();
    }

    @Test
    void 서류_필요_여부_조회도_파트너_관리자만_가능하다() {
        assertThatThrownBy(() -> service.getDocumentRequirement(new ManagementActor(60L, 7L, ShopRole.BRAND_ADMIN)))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ACCESS_MANAGE_FORBIDDEN));
        verifyNoInteractions(gateway);
    }

    private static OnurimApplicationDetail detail(OnurimApplicationStatus status) {
        return new OnurimApplicationDetail(3L, 7L, "꽃집", "홍길동", OnurimCompanyType.BOTH, status, "02-111-2222",
            "서울시 강남구", null, null, null, null, null, null, null, List.of(), null, null, null, null, null, NOW);
    }

    // #1157 슈퍼관리자 심사

    @Test
    void 슈퍼관리자는_신청_목록_상세를_본다_페이지_크기는_100까지() {
        OnurimApplicationPage page = new OnurimApplicationPage(List.of(detail(OnurimApplicationStatus.PENDING)), 0, 100, 1, 1);
        given(gateway.listForReview(9L, OnurimApplicationStatus.PENDING, 0, 100)).willReturn(page);
        given(gateway.getForReview(9L, 3L)).willReturn(detail(OnurimApplicationStatus.PENDING));

        assertThat(service.listForReview(SUPER, null, -1, 500)).isSameAs(page);
        assertThat(service.getForReview(SUPER, 3L).companyName()).isEqualTo("꽃집");
        verifyNoInteractions(audit);
    }

    @Test
    void 슈퍼관리자_승인은_온우림_관리자_id로_위임하고_대상_회사_감사_로그를_남긴다() {
        given(gateway.approve(9L, 3L, OnurimCompanyType.ORDERING)).willReturn(detail(OnurimApplicationStatus.APPROVED));

        service.approve(SUPER, 3L, OnurimCompanyType.ORDERING);

        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).recordAfterCommit(entry.capture());
        assertThat(entry.getValue().action()).isEqualTo(AuditAction.ONURIM_APPLICATION_APPROVE);
        assertThat(entry.getValue().companyId()).isEqualTo(7L);
        assertThat(entry.getValue().summary()).isEqualTo("온우림 이용 신청 승인: 꽃집 → 발주사");
    }

    @Test
    void 슈퍼관리자_반려는_사유를_다듬어_넘기고_감사_로그를_남긴다() {
        given(gateway.reject(9L, 3L, "서류 불일치")).willReturn(detail(OnurimApplicationStatus.REJECTED));

        service.reject(SUPER, 3L, "  서류 불일치 ");

        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).recordAfterCommit(entry.capture());
        assertThat(entry.getValue().action()).isEqualTo(AuditAction.ONURIM_APPLICATION_REJECT);
        assertThat(entry.getValue().summary()).isEqualTo("온우림 이용 신청 반려: 꽃집 — 서류 불일치");
    }

    @Test
    void 반려_사유가_비거나_500자를_넘으면_호출하지_않는다() {
        assertThatThrownBy(() -> service.reject(SUPER, 3L, " "))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ONURIM_REVIEW_INVALID));
        assertThatThrownBy(() -> service.reject(SUPER, 3L, "가".repeat(501)))
            .isInstanceOf(ShopBusinessException.class);
        assertThatThrownBy(() -> service.approve(SUPER, 3L, null))
            .isInstanceOf(ShopBusinessException.class);
        verifyNoInteractions(gateway, audit);
    }

    @Test
    void 파트너와_브랜드관리자는_심사_API_403() {
        for (ManagementActor actor : List.of(PARTNER, BRAND)) {
            for (Runnable call : List.<Runnable>of(
                    () -> service.listForReview(actor, OnurimApplicationStatus.PENDING, 0, 20),
                    () -> service.getForReview(actor, 3L),
                    () -> service.approve(actor, 3L, OnurimCompanyType.BOTH),
                    () -> service.reject(actor, 3L, "사유"))) {
                assertThatThrownBy(call::run).isInstanceOfSatisfying(ShopBusinessException.class,
                    e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ACCESS_MANAGE_FORBIDDEN));
            }
        }
        verifyNoInteractions(gateway, audit);
    }

    @Test
    void 슈퍼관리자는_파트너_신청서_API_는_그대로_막힌다() {
        assertThatThrownBy(() -> service.getLatest(SUPER)).isInstanceOf(ShopBusinessException.class);
        verifyNoInteractions(gateway);
    }
}
