package com.greenlink.shopcore.domain.customer.model;

import java.time.LocalDateTime;

/**
 * 가입 동의 기록. 필수(만 14세·약관·개인정보)는 agreedAt 에 함께, 선택 정보·광고 수신은 동의했을 때만 시각이 있다.
 */
public record MemberConsent(String termsVersion, String privacyVersion, LocalDateTime agreedAt,
                            LocalDateTime optionalAgreedAt, boolean marketingAgreed, LocalDateTime marketingAgreedAt) {
}
