package com.greenlink.shop.adapter.out.kakao;

import com.greenlink.shopcore.application.customerauth.dto.KakaoUser;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KakaoOAuthHttpClientTest {

    @Test
    void 인가_주소에_값을_인코딩해_넣는다() {
        String url = new KakaoOAuthHttpClient().authorizeUrl("rest-key",
            "https://dev-ai-flower.onurim.com/auth/kakao/callback", "a b&c");

        assertThat(url).startsWith("https://kauth.kakao.com/oauth/authorize?client_id=rest-key")
            .contains("redirect_uri=https%3A%2F%2Fdev-ai-flower.onurim.com%2Fauth%2Fkakao%2Fcallback")
            .contains("response_type=code")
            .contains("state=a+b%26c");
    }

    @Test
    void 사용자_정보에서_동의한_항목만_읽는다() {
        KakaoUser user = KakaoOAuthHttpClient.parseUser("""
            {"id":4012345678,"kakao_account":{"name":"김민수","phone_number":"+82 10-1234-5678",
             "has_gender":true,"gender":"male","age_range":"30~39","birthday":"0101"}}
            """);

        assertThat(user.id()).isEqualTo("4012345678");
        assertThat(user.name()).isEqualTo("김민수");
        assertThat(user.phone()).isEqualTo("+82 10-1234-5678");
        assertThat(user.gender()).isEqualTo("male");
        assertThat(user.birthyear()).isNull();
    }

    @Test
    void 카카오_계정_정보가_없어도_id_는_읽는다() {
        KakaoUser user = KakaoOAuthHttpClient.parseUser("{\"id\":1}");
        assertThat(user.id()).isEqualTo("1");
        assertThat(user.phone()).isNull();
    }
}
