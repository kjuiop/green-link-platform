package com.greenlink.shopcore.domain.sitesetting.model;

import java.util.Optional;

/**
 * 사이트 설정에 넣을 수 있는 항목. 화면은 이 목록대로 입력칸을 그린다.
 * 새 키는 여기에 한 줄 추가하고, 그 값을 쓰는 코드에서 SiteSettingQuery 로 읽는다.
 */
public enum SiteSettingKey {

    KAKAO_REST_API_KEY("카카오", "REST API 키", "wreath 장소 검색(장소 이름 → 주소)·카카오 로그인", true, true),
    KAKAO_CLIENT_SECRET("카카오", "Client Secret", "wreath 카카오 로그인(카카오 콘솔 > 보안)", true, false),
    TOSS_CLIENT_KEY("토스페이먼츠", "클라이언트 키",
        "wreath 결제창(결제위젯). 개발자센터 > API 키의 결제위젯 연동 키(test_gck_… / live_gck_…). 운영 서버는 live 키일 때만 결제창이 열려요", false, false,
        "^(test|live)_[a-z]*ck_[A-Za-z0-9_]+$"),
    TOSS_SECRET_KEY("토스페이먼츠", "시크릿 키",
        "결제 승인·취소. 클라이언트 키와 같은 세트(test_gsk_… / live_gsk_…), 테스트·운영 키를 섞지 마세요", true, true,
        "^(test|live)_[a-z]*sk_[A-Za-z0-9_]+$"),
    MENU_API_UNMAPPED_MODE("권한", "메뉴에 연결 안 된 API",
        "ALLOW_LOG = 허용하고 로그만 남김(기본), DENY = 거절. 메뉴 관리에서 모든 API 경로를 연결한 뒤 DENY 로 바꾸세요", false, false,
        "^(ALLOW_LOG|DENY)$");

    private final String provider;
    private final String label;
    private final String usage;
    private final boolean secret;
    private final boolean testable;
    /** 저장할 때 맞춰야 하는 형식(null 이면 검사 안 함) */
    private final java.util.regex.Pattern format;

    SiteSettingKey(String provider, String label, String usage, boolean secret, boolean testable) {
        this(provider, label, usage, secret, testable, null);
    }

    SiteSettingKey(String provider, String label, String usage, boolean secret, boolean testable, String format) {
        this.provider = provider;
        this.label = label;
        this.usage = usage;
        this.secret = secret;
        this.testable = testable;
        this.format = format == null ? null : java.util.regex.Pattern.compile(format);
    }

    /** 이 항목의 형식에 맞는 값인지(형식이 없으면 항상 true) */
    public boolean accepts(String value) {
        return format == null || format.matcher(value).matches();
    }

    public String provider() { return provider; }
    public String label() { return label; }
    public String usage() { return usage; }
    /** true 면 암호화해 저장하고 화면에는 끝 4자리만 보여 준다. */
    public boolean secret() { return secret; }
    /** true 면 [연결 확인]을 제공한다(SiteSettingTester 구현 필요). */
    public boolean testable() { return testable; }

    public static Optional<SiteSettingKey> parse(String value) {
        if (value == null) {
            return Optional.empty();
        }
        for (SiteSettingKey key : values()) {
            if (key.name().equals(value.trim())) {
                return Optional.of(key);
            }
        }
        return Optional.empty();
    }
}
