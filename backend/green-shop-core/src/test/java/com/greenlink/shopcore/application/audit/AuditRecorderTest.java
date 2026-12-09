package com.greenlink.shopcore.application.audit;

import com.greenlink.shopcore.application.audit.dto.AuditActor;
import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.port.AuditActorProvider;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.audit.model.AuditLog;
import com.greenlink.shopcore.domain.audit.port.AuditLogRepository;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AuditRecorderTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private final AuditLogRepository repository = mock(AuditLogRepository.class);
    private final AuditActorProvider actorProvider = mock(AuditActorProvider.class);
    private final ShopBrandRepository brandRepository = mock(ShopBrandRepository.class);
    private final AuditRecorder recorder = new AuditRecorder(repository, actorProvider, brandRepository,
        Clock.fixed(Instant.parse("2026-12-09T01:00:00Z"), ZONE));

    private AuditLog saved() {
        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(repository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void 행위자_IP_시각_대상을_남긴다() {
        given(actorProvider.current()).willReturn(new AuditActor(10L, ShopRole.PARTNER_ADMIN, 7L, "1.2.3.4"));
        recorder.record(AuditEntry.of(AuditAction.MEMBER_SUSPEND, 7L, null, "MEMBER", 5L, "브랜드관리자"));
        AuditLog log = saved();
        assertThat(log.actorAdminId()).isEqualTo(10L);
        assertThat(log.actorRole()).isEqualTo(ShopRole.PARTNER_ADMIN);
        assertThat(log.ip()).isEqualTo("1.2.3.4");
        assertThat(log.at()).isEqualTo(LocalDateTime.of(2026, 12, 9, 10, 0));
        assertThat(log.targetId()).isEqualTo("5");
        assertThat(log.companyId()).isEqualTo(7L);
    }

    @Test
    void 슈퍼가_브랜드를_바꾸면_브랜드의_회사로_남는다() {
        given(actorProvider.current()).willReturn(new AuditActor(1L, ShopRole.SUPER_ADMIN, null, null));
        given(brandRepository.findById(3L)).willReturn(Optional.of(ShopBrand.of(3L, 9L, "브랜드", null)));
        recorder.record(AuditEntry.of(AuditAction.SALE_PRICE_UPDATE, null, 3L, "SALE_SETTING", 1L, "x"));
        assertThat(saved().companyId()).isEqualTo(9L);
    }

    @Test
    void 회사와_브랜드가_없으면_행위자_회사() {
        given(actorProvider.current()).willReturn(new AuditActor(1L, ShopRole.SUPER_ADMIN, null, null));
        recorder.record(AuditEntry.of(AuditAction.MENU_REORDER, null, null, "MENU", null, "3개"));
        AuditLog log = saved();
        assertThat(log.companyId()).isNull();
        assertThat(log.targetId()).isNull();
    }

    @Test
    void 요약은_500자로_자른다() {
        given(actorProvider.current()).willReturn(AuditActor.NONE);
        recorder.record(AuditEntry.of(AuditAction.CUSTOMER_MEMO, 7L, null, "CUSTOMER", 1L, "가".repeat(800)));
        assertThat(saved().summary()).hasSize(AuditLog.SUMMARY_MAX).endsWith("…");
    }

    @Test
    void 저장_후_기록은_실패해도_예외를_던지지_않는다() {
        given(actorProvider.current()).willReturn(AuditActor.NONE);
        given(repository.save(org.mockito.ArgumentMatchers.any())).willThrow(new IllegalStateException("db down"));
        org.assertj.core.api.Assertions.assertThatCode(() -> recorder.recordAfterCommit(
            AuditEntry.of(AuditAction.SITE_SETTING_PUT, null, null, "SITE_SETTING", "X", "X 저장"))).doesNotThrowAnyException();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> recorder.record(
            AuditEntry.of(AuditAction.MEMBER_SUSPEND, 7L, null, "MEMBER", 1L, null))).isInstanceOf(IllegalStateException.class);
    }
}
