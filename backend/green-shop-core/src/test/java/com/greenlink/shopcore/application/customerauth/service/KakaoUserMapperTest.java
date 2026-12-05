package com.greenlink.shopcore.application.customerauth.service;

import com.greenlink.shopcore.application.customerauth.dto.KakaoUser;
import com.greenlink.shopcore.domain.customer.model.MemberProfile;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class KakaoUserMapperTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 5);

    @Test
    void 카카오_전화번호를_국내_휴대폰_숫자로_바꾼다() {
        assertThat(KakaoUserMapper.phone("+82 10-1234-5678")).isEqualTo("01012345678");
        assertThat(KakaoUserMapper.phone("010-1234-5678")).isEqualTo("01012345678");
        assertThat(KakaoUserMapper.phone("+1 415-555-0100")).isNull();
        assertThat(KakaoUserMapper.phone("+82 2-123-4567")).isNull();
        assertThat(KakaoUserMapper.phone(null)).isNull();
    }

    @Test
    void 성별과_연령대를_회원_값으로_바꾼다() {
        assertThat(KakaoUserMapper.gender("female")).isEqualTo("FEMALE");
        assertThat(KakaoUserMapper.gender("male")).isEqualTo("MALE");
        assertThat(KakaoUserMapper.gender("unknown")).isNull();
        assertThat(KakaoUserMapper.ageRange("30~39")).isEqualTo("30대");
        assertThat(KakaoUserMapper.ageRange("15~19")).isEqualTo("10대");
        assertThat(KakaoUserMapper.ageRange("70~79")).isEqualTo("70대 이상");
        assertThat(KakaoUserMapper.ageRange("90~")).isNull();
        assertThat(KakaoUserMapper.ageRange("1~9")).isNull();
    }

    @Test
    void 생일과_출생연도는_올바른_값만_받는다() {
        assertThat(KakaoUserMapper.birthday("0229")).isEqualTo("0229");
        assertThat(KakaoUserMapper.birthday("0431")).isNull();
        assertThat(KakaoUserMapper.birthyear("1990", TODAY)).isEqualTo("1990");
        assertThat(KakaoUserMapper.birthyear("2013", TODAY)).isNull();
    }

    @Test
    void 동의한_선택_정보가_하나라도_있으면_선택_정보가_있다() {
        MemberProfile some = KakaoUserMapper.profile(new KakaoUser("1", "김", "x", null, "30~39", null, null), TODAY);
        MemberProfile none = KakaoUserMapper.profile(new KakaoUser("1", "김", "x", null, null, null, null), TODAY);
        assertThat(KakaoUserMapper.hasAny(some)).isTrue();
        assertThat(some.ageRange()).isEqualTo("30대");
        assertThat(KakaoUserMapper.hasAny(none)).isFalse();
    }
}
