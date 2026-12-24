package com.greenlink.shopcore.application.sitesetting;

import com.greenlink.shopcore.application.ai.port.SecretCipher;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.sitesetting.dto.SiteSettingItem;
import com.greenlink.shopcore.application.sitesetting.dto.SiteSettingTestResult;
import com.greenlink.shopcore.application.sitesetting.port.SiteSettingTester;
import com.greenlink.shopcore.application.sitesetting.service.SiteSettingService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSetting;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;
import com.greenlink.shopcore.domain.sitesetting.port.SiteSettingRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/** 가상 데이터만 사용한다. */
class SiteSettingServiceTest {
    private final com.greenlink.shopcore.application.audit.service.AuditRecorder audit = org.mockito.Mockito.mock(com.greenlink.shopcore.application.audit.service.AuditRecorder.class);

    private static final SiteSettingKey KAKAO = SiteSettingKey.KAKAO_REST_API_KEY;
    private static final ManagementActor SUPER = new ManagementActor(1L, null, ShopRole.SUPER_ADMIN);

    /** 메모리 저장소. 읽은 횟수를 센다. */
    static class MemoryRepository implements SiteSettingRepository {
        final Map<SiteSettingKey, SiteSetting> rows = new EnumMap<>(SiteSettingKey.class);
        int reads;

        @Override public List<SiteSetting> findAll() { return new ArrayList<>(rows.values()); }
        @Override public Optional<SiteSetting> findByKey(SiteSettingKey key) { reads++; return Optional.ofNullable(rows.get(key)); }
        @Override public SiteSetting upsert(SiteSetting s) { rows.put(s.key(), s); return s; }
        @Override public void deleteByKey(SiteSettingKey key) { rows.remove(key); }
    }

    /** "enc:" 를 붙이는 가짜 암호화. */
    static class PrefixCipher implements SecretCipher {
        @Override public String encrypt(String plain) { return "enc:" + plain; }
        @Override public String decrypt(String cipher) {
            if (!cipher.startsWith("enc:")) throw new ShopBusinessException(ShopErrorCode.AI_UNAVAILABLE);
            return cipher.substring(4);
        }
    }

    static class RecordingTester implements SiteSettingTester {
        String received;
        @Override public SiteSettingKey key() { return KAKAO; }
        @Override public SiteSettingTestResult test(String value) { received = value; return new SiteSettingTestResult(true, "ok"); }
    }

    private final long[] now = {Instant.parse("2026-12-04T00:00:00Z").toEpochMilli()};
    private final Clock clock = new Clock() {
        @Override public ZoneId getZone() { return ZoneId.of("Asia/Seoul"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return Instant.ofEpochMilli(now[0]); }
    };
    private MemoryRepository repository;
    private RecordingTester tester;
    private SiteSettingService service;

    @BeforeEach
    void setUp() {
        repository = new MemoryRepository();
        tester = new RecordingTester();
        service = new SiteSettingService(repository, new PrefixCipher(), List.of(tester), clock, audit);
    }

    private static void assertCode(Throwable t, ShopErrorCode code) {
        assertThat(t).isInstanceOfSatisfying(ShopBusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    void 비밀_값은_암호화해_저장하고_끝_4자리만_돌려준다() {
        SiteSettingItem item = service.put(SUPER, "KAKAO_REST_API_KEY", "  kakao-plain-1234  ");

        assertThat(item.set()).isTrue();
        assertThat(item.preview()).isEqualTo("1234");
        assertThat(item.updatedAt()).isEqualTo(LocalDateTime.of(2026, 12, 4, 9, 0));
        SiteSetting row = repository.rows.get(KAKAO);
        assertThat(row.value()).isEqualTo("enc:kakao-plain-1234");
        assertThat(row.last4()).isEqualTo("1234");
        assertThat(row.updatedBy()).isEqualTo(1L);
        assertThat(service.value(KAKAO)).contains("kakao-plain-1234");
    }

    @Test
    void 감사_로그에는_키_이름만_남고_값은_남지_않는다() {
        service.put(SUPER, "KAKAO_REST_API_KEY", "kakao-plain-1234");
        service.put(SUPER, "KAKAO_REST_API_KEY", "");

        org.mockito.ArgumentCaptor<com.greenlink.shopcore.application.audit.dto.AuditEntry> audited =
            org.mockito.ArgumentCaptor.forClass(com.greenlink.shopcore.application.audit.dto.AuditEntry.class);
        org.mockito.Mockito.verify(audit, org.mockito.Mockito.times(2)).recordAfterCommit(audited.capture());
        assertThat(audited.getAllValues()).extracting(com.greenlink.shopcore.application.audit.dto.AuditEntry::summary)
            .containsExactly("KAKAO_REST_API_KEY 저장", "KAKAO_REST_API_KEY 삭제");
        assertThat(audited.getAllValues().toString()).doesNotContain("kakao-plain").doesNotContain("1234");
    }

    @Test
    void 토스_키는_형식이_맞아야_저장되고_클라이언트_키는_그대로_보여준다() {
        assertCode(catchThrowable(() -> service.put(SUPER, "TOSS_CLIENT_KEY", "test_gsk_secret")),
            ShopErrorCode.SITE_SETTING_FORMAT_INVALID);
        assertCode(catchThrowable(() -> service.put(SUPER, "TOSS_SECRET_KEY", "test_gck_client")),
            ShopErrorCode.SITE_SETTING_FORMAT_INVALID);
        assertCode(catchThrowable(() -> service.put(SUPER, "TOSS_SECRET_KEY", "sk_no_mode")),
            ShopErrorCode.SITE_SETTING_FORMAT_INVALID);

        SiteSettingItem client = service.put(SUPER, "TOSS_CLIENT_KEY", "test_gck_docs_Ovk5rk1EwkEbP0W43n07xlzm");
        assertThat(client.preview()).isEqualTo("test_gck_docs_Ovk5rk1EwkEbP0W43n07xlzm");
        SiteSettingItem secret = service.put(SUPER, "TOSS_SECRET_KEY", "live_gsk_abcDEF123");
        assertThat(secret.preview()).isEqualTo("F123");
        assertThat(repository.rows.get(SiteSettingKey.TOSS_SECRET_KEY).value()).isEqualTo("enc:live_gsk_abcDEF123");
        assertThat(service.put(SUPER, "TOSS_CLIENT_KEY", "  ").set()).isFalse();
    }

    @Test
    void 목록은_정의된_모든_항목을_미설정까지_준다() {
        assertThat(service.list(SUPER)).extracting(SiteSettingItem::key).containsExactly(SiteSettingKey.values());
        assertThat(service.list(SUPER).get(0).set()).isFalse();
        assertThat(service.list(SUPER).get(0).preview()).isNull();
    }

    @Test
    void 빈_값은_삭제다() {
        service.put(SUPER, "KAKAO_REST_API_KEY", "kakao-plain-1234");

        SiteSettingItem item = service.put(SUPER, "KAKAO_REST_API_KEY", " ");

        assertThat(item.set()).isFalse();
        assertThat(repository.rows).isEmpty();
        assertThat(service.value(KAKAO)).isEmpty();
    }

    @Test
    void 슈퍼관리자가_아니면_거부한다() {
        ManagementActor partner = new ManagementActor(5L, 7L, ShopRole.PARTNER_ADMIN);

        assertCode(catchThrowable(() -> service.list(partner)), ShopErrorCode.SITE_SETTING_FORBIDDEN);
        assertCode(catchThrowable(() -> service.put(partner, "KAKAO_REST_API_KEY", "x")), ShopErrorCode.SITE_SETTING_FORBIDDEN);
        assertCode(catchThrowable(() -> service.test(null, "KAKAO_REST_API_KEY")), ShopErrorCode.SITE_SETTING_FORBIDDEN);
        assertThat(repository.rows).isEmpty();
    }

    @Test
    void 모르는_키와_잘못된_값은_거부한다() {
        assertCode(catchThrowable(() -> service.put(SUPER, "UNKNOWN_KEY", "x")), ShopErrorCode.SITE_SETTING_KEY_UNKNOWN);
        assertCode(catchThrowable(() -> service.put(SUPER, "KAKAO_REST_API_KEY", "a".repeat(501))),
            ShopErrorCode.SITE_SETTING_VALUE_INVALID);
        assertCode(catchThrowable(() -> service.put(SUPER, "KAKAO_REST_API_KEY", "ab\ncd")),
            ShopErrorCode.SITE_SETTING_VALUE_INVALID);
        assertThat(repository.rows).isEmpty();
    }

    @Test
    void 연결_확인은_저장된_원문으로_테스터를_부르고_미설정이면_거부한다() {
        assertCode(catchThrowable(() -> service.test(SUPER, "KAKAO_REST_API_KEY")), ShopErrorCode.SITE_SETTING_NOT_SET);

        service.put(SUPER, "KAKAO_REST_API_KEY", "kakao-plain-1234");

        assertThat(service.test(SUPER, "KAKAO_REST_API_KEY").ok()).isTrue();
        assertThat(tester.received).isEqualTo("kakao-plain-1234");
    }

    @Test
    void 읽기는_1분_보관하고_저장하면_바로_비운다() {
        repository.rows.put(KAKAO, new SiteSetting(KAKAO, "enc:first-1111", "1111", 1L, LocalDateTime.now(clock)));

        assertThat(service.value(KAKAO)).contains("first-1111");
        repository.rows.put(KAKAO, new SiteSetting(KAKAO, "enc:direct-2222", "2222", 1L, LocalDateTime.now(clock)));
        assertThat(service.value(KAKAO)).contains("first-1111");
        assertThat(repository.reads).isEqualTo(1);

        now[0] += 61_000;
        assertThat(service.value(KAKAO)).contains("direct-2222");

        service.put(SUPER, "KAKAO_REST_API_KEY", "third-3333");
        assertThat(service.value(KAKAO)).contains("third-3333");
    }

    @Test
    void 복호화에_실패하면_미설정처럼_빈_값() {
        repository.rows.put(KAKAO, new SiteSetting(KAKAO, "broken", "0000", 1L, LocalDateTime.now(clock)));

        assertThat(service.value(KAKAO)).isEmpty();
    }

    @Test
    void 연결_확인에서_복호화에_실패하면_다시_저장하라고_안내한다() {
        repository.rows.put(KAKAO, new SiteSetting(KAKAO, "broken", "0000", 1L, LocalDateTime.now(clock)));

        SiteSettingTestResult result = service.test(SUPER, "KAKAO_REST_API_KEY");

        assertThat(result.ok()).isFalse();
        assertThat(result.message()).contains("다시 저장");
        assertThat(tester.received).isNull();
    }
}
