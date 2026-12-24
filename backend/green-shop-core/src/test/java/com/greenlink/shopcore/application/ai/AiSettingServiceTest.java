package com.greenlink.shopcore.application.ai;

import com.greenlink.shopcore.application.ai.dto.AiCredentials;
import com.greenlink.shopcore.application.ai.dto.AiSettingSummary;
import com.greenlink.shopcore.application.ai.port.AiEventReader;
import com.greenlink.shopcore.application.ai.port.SecretCipher;
import com.greenlink.shopcore.application.ai.service.AiSettingService;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.ai.model.AiProvider;
import com.greenlink.shopcore.domain.ai.model.CompanyAiSetting;
import com.greenlink.shopcore.domain.ai.port.CompanyAiSettingRepository;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AiSettingServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 10, 0);
    private static final String DEFAULT_MODEL = "claude-haiku-5-5";
    private static final String KEY = "sk-ant-api03-abcdefghijklmnopqrstuvwxyz1234";

    @Mock com.greenlink.shopcore.application.audit.service.AuditRecorder audit;
    @Mock CompanyAiSettingRepository repository;
    @Mock SecretCipher cipher;
    @Mock AiEventReader reader;

    private AiSettingService service;

    private final ManagementActor superAdmin = new ManagementActor(1L, null, ShopRole.SUPER_ADMIN);
    private final ManagementActor partner = new ManagementActor(2L, 7L, ShopRole.PARTNER_ADMIN);

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        service = new AiSettingService(repository, cipher, reader, clock, DEFAULT_MODEL, audit);
    }

    private static void assertCode(Throwable t, ShopErrorCode code) {
        assertThat(t).isInstanceOfSatisfying(ShopBusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    private static CompanyAiSetting existing() {
        return CompanyAiSetting.of(10L, 0L, 7L, AiProvider.ANTHROPIC, "v1:old", "0000", null, true, 1L, NOW.minusDays(1));
    }

    @Test
    void 처음_등록하면_키를_검증하고_암호화해_저장하며_원문은_반환하지_않는다() {
        given(repository.findByCompanyId(7L)).willReturn(Optional.empty());
        given(cipher.encrypt(KEY)).willReturn("v1:encrypted");
        given(repository.save(any(CompanyAiSetting.class))).willAnswer(i -> i.getArgument(0));

        AiSettingSummary summary = service.put(partner, 7L, "  " + KEY + " ", null, true);

        ArgumentCaptor<AiCredentials> creds = ArgumentCaptor.forClass(AiCredentials.class);
        verify(reader).verify(creds.capture());
        assertThat(creds.getValue().apiKey()).isEqualTo(KEY);
        assertThat(creds.getValue().model()).isEqualTo(DEFAULT_MODEL);

        ArgumentCaptor<CompanyAiSetting> saved = ArgumentCaptor.forClass(CompanyAiSetting.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getEncryptedKey()).isEqualTo("v1:encrypted");
        assertThat(saved.getValue().getKeyLast4()).isEqualTo("1234");
        assertThat(saved.getValue().getUpdatedByAdminId()).isEqualTo(2L);

        assertThat(summary.configured()).isTrue();
        assertThat(summary.keyLast4()).isEqualTo("1234");
        assertThat(summary.verification().ok()).isTrue();
        assertThat(summary.toString()).doesNotContain(KEY).doesNotContain("v1:encrypted");
        org.mockito.ArgumentCaptor<com.greenlink.shopcore.application.audit.dto.AuditEntry> audited =
            org.mockito.ArgumentCaptor.forClass(com.greenlink.shopcore.application.audit.dto.AuditEntry.class);
        verify(audit).recordAfterCommit(audited.capture());
        assertThat(audited.getValue().summary()).isEqualTo("키 등록 · 모델 " + DEFAULT_MODEL + "(기본) · 사용")
            .doesNotContain(KEY).doesNotContain("1234");
        assertThat(audited.getValue().companyId()).isEqualTo(7L);
    }

    @Test
    void 키_검증에_실패하면_저장하지_않는다() {
        given(repository.findByCompanyId(7L)).willReturn(Optional.empty());
        doThrow(new ShopBusinessException(ShopErrorCode.AI_KEY_INVALID)).when(reader).verify(any(AiCredentials.class));

        assertThatThrownBy(() -> service.put(partner, 7L, KEY, null, true)).satisfies(t -> assertCode(t, ShopErrorCode.AI_KEY_INVALID));
        verify(repository, never()).save(any());
        verify(cipher, never()).encrypt(anyString());
    }

    @Test
    void 모델을_찾을_수_없으면_저장하지_않는다() {
        given(repository.findByCompanyId(7L)).willReturn(Optional.empty());
        doThrow(new ShopBusinessException(ShopErrorCode.AI_MODEL_INVALID)).when(reader).verify(any(AiCredentials.class));

        assertThatThrownBy(() -> service.put(partner, 7L, KEY, "no-such-model", true)).satisfies(t -> assertCode(t, ShopErrorCode.AI_MODEL_INVALID));
        verify(repository, never()).save(any());
    }

    @Test
    void 크레딧_부족으로_검증이_실패해도_키는_저장하고_사유를_돌려준다() {
        given(repository.findByCompanyId(7L)).willReturn(Optional.empty());
        given(cipher.encrypt(KEY)).willReturn("v1:encrypted");
        given(repository.save(any(CompanyAiSetting.class))).willAnswer(i -> i.getArgument(0));
        doThrow(new ShopBusinessException(ShopErrorCode.AI_CREDIT_LOW)).when(reader).verify(any(AiCredentials.class));

        AiSettingSummary summary = service.put(partner, 7L, KEY, null, true);

        verify(repository).save(any(CompanyAiSetting.class));
        assertThat(summary.configured()).isTrue();
        assertThat(summary.verification().ok()).isFalse();
        assertThat(summary.verification().code()).isEqualTo(ShopErrorCode.AI_CREDIT_LOW.getCode());
    }

    @Test
    void 일시_오류로_검증이_실패해도_키는_저장한다() {
        given(repository.findByCompanyId(7L)).willReturn(Optional.empty());
        given(cipher.encrypt(KEY)).willReturn("v1:encrypted");
        given(repository.save(any(CompanyAiSetting.class))).willAnswer(i -> i.getArgument(0));
        doThrow(new ShopBusinessException(ShopErrorCode.AI_UNAVAILABLE)).when(reader).verify(any(AiCredentials.class));

        AiSettingSummary summary = service.put(partner, 7L, KEY, null, true);

        verify(repository).save(any(CompanyAiSetting.class));
        assertThat(summary.verification().code()).isEqualTo(ShopErrorCode.AI_UNAVAILABLE.getCode());
    }

    @Test
    void 저장된_키를_확인하면_복호화한_키로_검증하고_설정은_바꾸지_않는다() {
        given(repository.findByCompanyId(7L)).willReturn(Optional.of(existing()));
        given(cipher.decrypt("v1:old")).willReturn(KEY);

        AiSettingSummary summary = service.verify(partner, 7L);

        ArgumentCaptor<AiCredentials> creds = ArgumentCaptor.forClass(AiCredentials.class);
        verify(reader).verify(creds.capture());
        assertThat(creds.getValue().apiKey()).isEqualTo(KEY);
        assertThat(creds.getValue().model()).isEqualTo(DEFAULT_MODEL);
        assertThat(summary.verification().ok()).isTrue();
        verify(repository, never()).save(any());
    }

    @Test
    void 저장된_키_확인이_실패하면_사유를_돌려준다() {
        given(repository.findByCompanyId(7L)).willReturn(Optional.of(existing()));
        given(cipher.decrypt("v1:old")).willReturn(KEY);
        doThrow(new ShopBusinessException(ShopErrorCode.AI_KEY_INVALID)).when(reader).verify(any(AiCredentials.class));

        AiSettingSummary summary = service.verify(superAdmin, 7L);

        assertThat(summary.verification().ok()).isFalse();
        assertThat(summary.verification().code()).isEqualTo(ShopErrorCode.AI_KEY_INVALID.getCode());
    }

    @Test
    void 키가_없는_회사의_키_확인과_다른_회사_파트너의_키_확인은_거부한다() {
        given(repository.findByCompanyId(7L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.verify(partner, 7L)).satisfies(t -> assertCode(t, ShopErrorCode.AI_KEY_INVALID));
        assertThatThrownBy(() -> service.verify(partner, 8L)).satisfies(t -> assertCode(t, ShopErrorCode.AI_SETTING_FORBIDDEN));
        verify(reader, never()).verify(any());
    }

    @Test
    void 형식이_틀린_키는_외부_호출_없이_거부한다() {
        given(repository.findByCompanyId(7L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.put(partner, 7L, "sk-wrong-key", null, true)).satisfies(t -> assertCode(t, ShopErrorCode.AI_KEY_INVALID));
        assertThatThrownBy(() -> service.put(partner, 7L, "sk-ant- with space 1234567890123", null, true)).satisfies(t -> assertCode(t, ShopErrorCode.AI_KEY_INVALID));
        verify(reader, never()).verify(any());
    }

    @Test
    void 모델_형식이_틀리면_거부한다() {
        assertThatThrownBy(() -> service.put(partner, 7L, KEY, "bad model!", true)).satisfies(t -> assertCode(t, ShopErrorCode.AI_MODEL_INVALID));
        verify(reader, never()).verify(any());
    }

    @Test
    void 키_없이_저장하면_기존_키는_유지하고_모델과_사용여부만_바꾼다() {
        CompanyAiSetting setting = existing();
        given(repository.findByCompanyId(7L)).willReturn(Optional.of(setting));
        given(repository.save(setting)).willReturn(setting);

        AiSettingSummary summary = service.put(partner, 7L, "", "claude-sonnet-4-6", false);

        assertThat(setting.getEncryptedKey()).isEqualTo("v1:old");
        assertThat(summary.model()).isEqualTo("claude-sonnet-4-6");
        assertThat(summary.enabled()).isFalse();
        verify(reader, never()).verify(any());
        verify(cipher, never()).encrypt(anyString());
    }

    @Test
    void 등록된_키가_없는데_키도_없이_저장하면_거부한다() {
        given(repository.findByCompanyId(7L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.put(partner, 7L, null, null, true)).satisfies(t -> assertCode(t, ShopErrorCode.AI_KEY_INVALID));
    }

    @Test
    void 새_키를_넣으면_기존_설정의_키를_교체한다() {
        CompanyAiSetting setting = existing();
        given(repository.findByCompanyId(7L)).willReturn(Optional.of(setting));
        given(cipher.encrypt(KEY)).willReturn("v1:new");
        given(repository.save(setting)).willReturn(setting);

        service.put(superAdmin, 7L, KEY, null, true);

        assertThat(setting.getEncryptedKey()).isEqualTo("v1:new");
        assertThat(setting.getKeyLast4()).isEqualTo("1234");
        assertThat(setting.getUpdatedByAdminId()).isEqualTo(1L);
    }

    @Test
    void 미등록_회사는_notConfigured_를_반환한다() {
        given(repository.findByCompanyId(7L)).willReturn(Optional.empty());

        assertThat(service.get(partner, 7L).configured()).isFalse();
    }

    @Test
    void 슈퍼관리자는_어느_회사든_접근하고_파트너는_자기_회사만_접근한다() {
        given(repository.findByCompanyId(9L)).willReturn(Optional.empty());

        assertThat(service.get(superAdmin, 9L).configured()).isFalse();
        assertThatThrownBy(() -> service.get(partner, 9L)).satisfies(t -> assertCode(t, ShopErrorCode.AI_SETTING_FORBIDDEN));
    }

    @Test
    void 브랜드_관리자와_권한_없는_호출자는_거부한다() {
        ManagementActor brandAdmin = new ManagementActor(3L, 7L, ShopRole.BRAND_ADMIN);
        ManagementActor noRole = new ManagementActor(4L, 7L, null);

        assertThatThrownBy(() -> service.get(brandAdmin, 7L)).satisfies(t -> assertCode(t, ShopErrorCode.AI_SETTING_FORBIDDEN));
        assertThatThrownBy(() -> service.put(brandAdmin, 7L, KEY, null, true)).satisfies(t -> assertCode(t, ShopErrorCode.AI_SETTING_FORBIDDEN));
        assertThatThrownBy(() -> service.delete(brandAdmin, 7L)).satisfies(t -> assertCode(t, ShopErrorCode.AI_SETTING_FORBIDDEN));
        assertThatThrownBy(() -> service.get(noRole, 7L)).satisfies(t -> assertCode(t, ShopErrorCode.AI_SETTING_FORBIDDEN));
        assertThatThrownBy(() -> service.get(null, 7L)).satisfies(t -> assertCode(t, ShopErrorCode.AI_SETTING_FORBIDDEN));
        verify(repository, never()).deleteByCompanyId(any());
    }

    @Test
    void 파트너_관리자는_자기_회사_설정을_삭제할_수_있다() {
        service.delete(partner, 7L);

        verify(repository).deleteByCompanyId(7L);
    }
}
