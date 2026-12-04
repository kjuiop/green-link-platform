package com.greenlink.shop.adapter.out.place;

import com.greenlink.shopcore.application.place.dto.PlaceCandidate;
import org.junit.jupiter.api.Test;

import java.net.http.HttpClient;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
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
    void 키가_없으면_카카오를_부르지_않고_빈_목록() {
        HttpClient http = mock(HttpClient.class);

        assertThat(new KakaoLocalPlaceSearcher(" ", http, System::currentTimeMillis).search("가상 호텔", 3)).isEmpty();
        verifyNoInteractions(http);
    }
}
