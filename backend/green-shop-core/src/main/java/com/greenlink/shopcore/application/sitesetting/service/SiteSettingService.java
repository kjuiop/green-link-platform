package com.greenlink.shopcore.application.sitesetting.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.application.ai.port.SecretCipher;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.sitesetting.dto.SiteSettingItem;
import com.greenlink.shopcore.application.sitesetting.dto.SiteSettingTestResult;
import com.greenlink.shopcore.application.sitesetting.port.SiteSettingTester;
import com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingQuery;
import com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingUseCase;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSetting;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;
import com.greenlink.shopcore.domain.sitesetting.port.SiteSettingRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 사이트 공통 외부 API 키. 비밀 값은 SecretCipher(마스터 키 SHOP_SECRET_KEY)로 암호화해 저장한다.
 * 읽기(SiteSettingQuery)는 1분 보관해 매 요청 DB 를 보지 않고, 저장·삭제하면 바로 비운다.
 * 연결 확인이 외부 API 를 부르므로 @Transactional 을 두지 않는다(저장소가 자체 트랜잭션).
 */
@Service
public class SiteSettingService implements SiteSettingUseCase, SiteSettingQuery {

    private static final Logger log = LoggerFactory.getLogger(SiteSettingService.class);
    static final int MAX_VALUE_LENGTH = 500;
    static final Duration CACHE_TTL = Duration.ofMinutes(1);
    private static final Pattern CONTROL = Pattern.compile("\\p{Cntrl}");

    private record Cached(Optional<String> value, long expiresAt) {}

    private final SiteSettingRepository repository;
    private final SecretCipher cipher;
    private final Map<SiteSettingKey, SiteSettingTester> testers;
    private final Clock clock;
    private final AuditRecorder audit;
    private final Map<SiteSettingKey, Cached> cache = new ConcurrentHashMap<>();

    public SiteSettingService(SiteSettingRepository repository, SecretCipher cipher, List<SiteSettingTester> testers,
                              Clock clock, AuditRecorder audit) {
        this.audit = audit;
        this.repository = repository;
        this.cipher = cipher;
        this.testers = new EnumMap<>(SiteSettingKey.class);
        testers.forEach(t -> this.testers.put(t.key(), t));
        this.clock = clock;
    }

    @Override
    public List<SiteSettingItem> list(ManagementActor actor) {
        authorize(actor);
        Map<SiteSettingKey, SiteSetting> saved = repository.findAll().stream()
            .collect(Collectors.toMap(SiteSetting::key, Function.identity(), (a, b) -> a));
        return Arrays.stream(SiteSettingKey.values()).map(k -> item(k, saved.get(k))).toList();
    }

    @Override
    public SiteSettingItem put(ManagementActor actor, String rawKey, String rawValue) {
        authorize(actor);
        SiteSettingKey key = parse(rawKey);
        String value = rawValue == null ? "" : rawValue.trim();
        if (value.length() > MAX_VALUE_LENGTH || CONTROL.matcher(value).find()) {
            throw new ShopBusinessException(ShopErrorCode.SITE_SETTING_VALUE_INVALID);
        }
        if (!value.isEmpty() && !key.accepts(value)) {
            throw new ShopBusinessException(ShopErrorCode.SITE_SETTING_FORMAT_INVALID);
        }
        try {
            if (value.isEmpty()) {
                repository.deleteByKey(key);
                log.info("site-setting.deleted key={} adminId={}", key, actor.adminId());
                audit.recordAfterCommit(entry(key, "삭제"));
                return item(key, null);
            }
            SiteSetting saved = repository.upsert(new SiteSetting(key,
                key.secret() ? cipher.encrypt(value) : value,
                key.secret() ? last4(value) : null,
                actor.adminId(), LocalDateTime.now(clock)));
            log.info("site-setting.saved key={} adminId={}", key, actor.adminId());
            audit.recordAfterCommit(entry(key, "저장"));
            return item(key, saved);
        } finally {
            cache.remove(key);
        }
    }

    /** 값은 기록하지 않는다(비밀값 보호). 저장소가 자체 트랜잭션이라 저장 직후 따로 기록. */
    private static AuditEntry entry(SiteSettingKey key, String what) {
        return AuditEntry.of(AuditAction.SITE_SETTING_PUT, null, null, "SITE_SETTING", key.name(), key.name() + " " + what);
    }

    @Override
    public SiteSettingTestResult test(ManagementActor actor, String rawKey) {
        authorize(actor);
        SiteSettingKey key = parse(rawKey);
        SiteSettingTester tester = testers.get(key);
        if (!key.testable() || tester == null) {
            throw new ShopBusinessException(ShopErrorCode.SITE_SETTING_TEST_UNSUPPORTED);
        }
        if (repository.findByKey(key).isEmpty()) {
            throw new ShopBusinessException(ShopErrorCode.SITE_SETTING_NOT_SET);
        }
        Optional<String> value;
        try {
            value = load(key);
        } catch (RuntimeException e) {
            // 마스터 키(SHOP_SECRET_KEY) 변경 등으로 저장된 값을 열 수 없다
            log.warn("site-setting.test.decrypt-failed key={} reason={}", key, e.getClass().getSimpleName());
            return new SiteSettingTestResult(false, "저장된 값을 열 수 없어요. 키를 다시 저장해 주세요.");
        }
        return value.map(tester::test)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.SITE_SETTING_NOT_SET));
    }

    @Override
    public Optional<String> value(SiteSettingKey key) {
        long now = clock.millis();
        Cached hit = cache.get(key);
        if (hit != null && hit.expiresAt() > now) {
            return hit.value();
        }
        Optional<String> loaded;
        try {
            loaded = load(key);
        } catch (RuntimeException e) {
            // 복호화 실패(마스터 키 변경 등)·DB 오류는 미설정처럼 다룬다. 기능은 키 없을 때 흐름으로 간다
            log.warn("site-setting.read.failed key={} reason={}", key, e.getClass().getSimpleName());
            loaded = Optional.empty();
        }
        cache.put(key, new Cached(loaded, now + CACHE_TTL.toMillis()));
        return loaded;
    }

    private Optional<String> load(SiteSettingKey key) {
        return repository.findByKey(key)
            .map(s -> key.secret() ? cipher.decrypt(s.value()) : s.value())
            .filter(v -> !v.isBlank());
    }

    private static SiteSettingItem item(SiteSettingKey key, SiteSetting saved) {
        if (saved == null) {
            return new SiteSettingItem(key, false, null, null);
        }
        return new SiteSettingItem(key, true, key.secret() ? saved.last4() : saved.value(), saved.updatedAt());
    }

    private static String last4(String value) {
        return value.length() <= 4 ? value : value.substring(value.length() - 4);
    }

    private static SiteSettingKey parse(String rawKey) {
        return SiteSettingKey.parse(rawKey)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.SITE_SETTING_KEY_UNKNOWN));
    }

    private static void authorize(ManagementActor actor) {
        if (actor == null || actor.role() != ShopRole.SUPER_ADMIN) {
            throw new ShopBusinessException(ShopErrorCode.SITE_SETTING_FORBIDDEN);
        }
    }
}
