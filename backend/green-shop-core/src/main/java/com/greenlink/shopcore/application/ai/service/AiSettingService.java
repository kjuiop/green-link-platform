package com.greenlink.shopcore.application.ai.service;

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

    public AiSettingService(CompanyAiSettingRepository repository, SecretCipher cipher, AiEventReader reader,
                            Clock clock, @Value("${shop.ai.default-model:claude-haiku-4-5-20251001}") String defaultModel) {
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
            return AiSettingSummary.from(repository.save(existing));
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
        return AiSettingSummary.from(repository.save(saved)).withVerification(verification);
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
