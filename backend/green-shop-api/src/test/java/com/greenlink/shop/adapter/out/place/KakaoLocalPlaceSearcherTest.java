package com.greenlink.shop.adapter.out.place;

import com.greenlink.shopcore.application.place.dto.PlaceCandidate;
import org.junit.jupiter.api.Test;

import com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingQuery;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;
import org.mockito.ArgumentCaptor;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Optional;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** 가상 데이터만 사용한다. */
class KakaoLocalPlaceSearcherTest {

    @Test
    void 응답에서_장소명_주소와_시도_시군구를_꺼내고_지번이_없으면_도로명을_쓴다() {
        String body = """
            {"documents":[
              {"place_name":"가상호텔 웨딩홀","address_name":"서울 구로구 가상동 1-1","road_address_name":"서울 구로구 가상로 10",
               "category_name":"가정,생활 > 결혼 > 웨딩홀"},
              {"place_name":"가상컨벤션","address_name":"","road_address_name":"경기 수원시 권선구 가상로 2"}
            ],"meta":{"total_count":2}}""";

        List<PlaceCandidate> places = KakaoLocalPlaceSearcher.parse(body);

        assertThat(places).hasSize(2);
        assertThat(places.get(0)).isEqualTo(new PlaceCandidate("가상호텔 웨딩홀", "서울 구로구 가상동 1-1",
            "서울 구로구 가상로 10", "서울", "구로구", "가정,생활 > 결혼 > 웨딩홀"));
        assertThat(places.get(1).address()).isEqualTo("경기 수원시 권선구 가상로 2");
        assertThat(places.get(1).sido()).isEqualTo("경기");
        assertThat(places.get(1).sigungu()).isEqualTo("수원시");
    }

    @Test
    void 세종은_시군구가_없어_비운다() {
        String body = """
            {"documents":[{"place_name":"가상 컨벤션","address_name":"세종특별자치시 가상동 1",
              "road_address_name":"세종특별자치시 가상대로 10"}]}""";

        PlaceCandidate place = KakaoLocalPlaceSearcher.parse(body).get(0);

        assertThat(place.sido()).isEqualTo("세종특별자치시");
        assertThat(place.sigungu()).isEmpty();
    }

    @Test
    void 결과가_없거나_형식이_다르면_빈_목록() {
        assertThat(KakaoLocalPlaceSearcher.parse("{\"documents\":[]}")).isEmpty();
        assertThat(KakaoLocalPlaceSearcher.parse("{}")).isEmpty();
    }

    @Test
    void 사이트_설정에_키가_없으면_카카오를_부르지_않고_빈_목록() {
        HttpClient http = mock(HttpClient.class);
        SiteSettingQuery settings = key -> Optional.empty();

        assertThat(new KakaoLocalPlaceSearcher(settings, http, System::currentTimeMillis).search("가상 호텔", 3)).isEmpty();
        verifyNoInteractions(http);
    }

    @Test
    @SuppressWarnings("unchecked")
    void 사이트_설정의_키로_부르고_같은_검색어는_다시_부르지_않는다() throws Exception {
        HttpClient http = mock(HttpClient.class);
        HttpResponse<String> response = mock(HttpResponse.class);
        given(response.statusCode()).willReturn(200);
        given(response.body()).willReturn(
            "{\"documents\":[{\"place_name\":\"가상호텔\",\"address_name\":\"서울 구로구 가상동 1\"}]}");
        given(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).willReturn(response);
        SiteSettingQuery settings = key -> key == SiteSettingKey.KAKAO_REST_API_KEY ? Optional.of("kakao-key") : Optional.empty();
        KakaoLocalPlaceSearcher searcher = new KakaoLocalPlaceSearcher(settings, http, () -> 1_000L);

        assertThat(searcher.search("가상 호텔", 3)).extracting(PlaceCandidate::sigungu).containsExactly("구로구");
        assertThat(searcher.search("가상 호텔", 3)).hasSize(1);

        ArgumentCaptor<HttpRequest> request = ArgumentCaptor.forClass(HttpRequest.class);
        verify(http, times(1)).send(request.capture(), any(HttpResponse.BodyHandler.class));
        assertThat(request.getValue().headers().firstValue("Authorization")).contains("KakaoAK kakao-key");
    }

    @Test
    void 연결_확인은_상태_코드로_안내한다() {
        assertThat(KakaoRestKeyTester.result(200).ok()).isTrue();
        assertThat(KakaoRestKeyTester.result(401).message()).contains("키가 올바르지 않아요");
        assertThat(KakaoRestKeyTester.result(403).message()).contains("카카오맵");
        assertThat(KakaoRestKeyTester.result(500).ok()).isFalse();
    }
}
