package com.greenlink.shopcore.application.ai.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.application.ai.dto.AiCredentials;
import com.greenlink.shopcore.application.ai.dto.AiSettingSummary;
import com.greenlink.shopcore.application.ai.dto.AiVerification;
import com.greenlink.shopcore.application.ai.port.AiEventReader;
import com.greenlink.shopcore.application.ai.port.SecretCipher;
import com.greenlink.shopcore.application.ai.usecase.AiSettingUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.ai.model.AiProvider;
import com.greenlink.shopcore.domain.ai.model.CompanyAiSetting;
import com.greenlink.shopcore.domain.ai.port.CompanyAiSettingRepository;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.regex.Pattern;

/** 외부 키 확인 호출 동안 DB 커넥션을 잡지 않도록 @Transactional 을 두지 않는다(저장소 호출이 각자 트랜잭션). */
@Service
public class AiSettingService implements AiSettingUseCase {

    private static final Pattern KEY_PATTERN = Pattern.compile("^sk-ant-\\S{13,293}$");
    private static final Pattern MODEL_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{1,100}$");

    private final CompanyAiSettingRepository repository;
    private final SecretCipher cipher;
    private final AiEventReader reader;
    private final Clock clock;
    private final String defaultModel;
    private final AuditRecorder audit;

    public AiSettingService(CompanyAiSettingRepository repository, SecretCipher cipher, AiEventReader reader,
                            Clock clock, @Value("${shop.ai.default-model:claude-haiku-5-5}") String defaultModel,
                            AuditRecorder audit) {
        this.audit = audit;
        this.repository = repository;
        this.cipher = cipher;
        this.reader = reader;
        this.clock = clock;
        this.defaultModel = defaultModel;
    }

    @Override
    public AiSettingSummary get(ManagementActor actor, Long companyId) {
        authorize(actor, companyId);
        return repository.findByCompanyId(companyId).map(AiSettingSummary::from).orElseGet(AiSettingSummary::notConfigured);
    }

    @Override
    public AiSettingSummary put(ManagementActor actor, Long companyId, String apiKey, String model, boolean enabled) {
        authorize(actor, companyId);
        String normalizedModel = normalizeModel(model);
        LocalDateTime now = LocalDateTime.now(clock);
        CompanyAiSetting existing = repository.findByCompanyId(companyId).orElse(null);

        if (apiKey == null || apiKey.isBlank()) {
            if (existing == null) {
                throw new ShopBusinessException(ShopErrorCode.AI_KEY_INVALID);
            }
            existing.changeOptions(normalizedModel, enabled, actor.adminId(), now);
            AiSettingSummary summary = AiSettingSummary.from(repository.save(existing));
            audit.recordAfterCommit(entry(AuditAction.AI_SETTING_PUT, companyId, options(normalizedModel, enabled)));
            return summary;
        }

        String key = apiKey.trim();
        if (!KEY_PATTERN.matcher(key).matches()) {
            throw new ShopBusinessException(ShopErrorCode.AI_KEY_INVALID);
        }
        AiVerification verification = verifyKey(
            new AiCredentials(companyId, AiProvider.ANTHROPIC, key, normalizedModel != null ? normalizedModel : defaultModel));
        String encrypted = cipher.encrypt(key);
        String last4 = key.substring(key.length() - 4);
        CompanyAiSetting saved;
        if (existing == null) {
            saved = CompanyAiSetting.register(companyId, AiProvider.ANTHROPIC, encrypted, last4, normalizedModel,
                enabled, actor.adminId(), now);
        } else {
            existing.replaceKey(encrypted, last4, normalizedModel, enabled, actor.adminId(), now);
            saved = existing;
        }
        AiSettingSummary summary = AiSettingSummary.from(repository.save(saved)).withVerification(verification);
        audit.recordAfterCommit(entry(AuditAction.AI_SETTING_PUT, companyId, "키 " + (existing == null ? "등록" : "교체")
            + " · " + options(normalizedModel, enabled)));
        return summary;
    }

    @Override
    public AiSettingSummary verify(ManagementActor actor, Long companyId) {
        authorize(actor, companyId);
        CompanyAiSetting existing = repository.findByCompanyId(companyId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.AI_KEY_INVALID));
        AiCredentials credentials = new AiCredentials(companyId, existing.getProvider(), cipher.decrypt(existing.getEncryptedKey()),
            existing.getModel() != null ? existing.getModel() : defaultModel);
        AiVerification verification;
        try {
            reader.verify(credentials);
            verification = AiVerification.success();
        } catch (ShopBusinessException e) {
            verification = AiVerification.failure(failureCode(e));
        }
        return AiSettingSummary.from(existing).withVerification(verification);
    }

    /** 키 자체가 거부됐거나 모델이 없을 때만 예외로 저장을 막고, 크레딧 부족·일시 오류는 결과 값으로 돌려준다. */
    private AiVerification verifyKey(AiCredentials credentials) {
        try {
            reader.verify(credentials);
            return AiVerification.success();
        } catch (ShopBusinessException e) {
            ShopErrorCode code = failureCode(e);
            if (code == ShopErrorCode.AI_KEY_INVALID || code == ShopErrorCode.AI_MODEL_INVALID) {
                throw e;
            }
            return AiVerification.failure(code);
        }
    }

    private static ShopErrorCode failureCode(ShopBusinessException e) {
        return e.getErrorCode() instanceof ShopErrorCode code ? code : ShopErrorCode.AI_UNAVAILABLE;
    }

    @Override
    public void delete(ManagementActor actor, Long companyId) {
        authorize(actor, companyId);
        repository.deleteByCompanyId(companyId);
        audit.recordAfterCommit(entry(AuditAction.AI_SETTING_DELETE, companyId, null));
    }

    /** 키 값은 기록하지 않는다. 저장소가 자체 트랜잭션이라 저장 직후 따로 기록. */
    private static AuditEntry entry(AuditAction action, Long companyId, String summary) {
        return AuditEntry.of(action, companyId, null, "AI_SETTING", companyId, summary);
    }

    private String options(String model, boolean enabled) {
        return "모델 " + (model != null ? model : defaultModel + "(기본)") + " · " + (enabled ? "사용" : "사용 안 함");
    }

    private static String normalizeModel(String model) {
        if (model == null || model.isBlank()) {
            return null;
        }
        String trimmed = model.trim();
        if (!MODEL_PATTERN.matcher(trimmed).matches()) {
            throw new ShopBusinessException(ShopErrorCode.AI_MODEL_INVALID);
        }
        return trimmed;
    }

    private static void authorize(ManagementActor actor, Long companyId) {
        if (actor == null || actor.role() == null || companyId == null) {
            throw new ShopBusinessException(ShopErrorCode.AI_SETTING_FORBIDDEN);
        }
        boolean allowed = actor.role() == ShopRole.SUPER_ADMIN
            || (actor.role() == ShopRole.PARTNER_ADMIN && companyId.equals(actor.companyId()));
        if (!allowed) {
            throw new ShopBusinessException(ShopErrorCode.AI_SETTING_FORBIDDEN);
        }
    }
}
