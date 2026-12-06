package com.greenlink.shopcore.application.place;

import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import com.greenlink.shopcore.application.place.dto.PlaceCandidate;
import com.greenlink.shopcore.application.place.port.PlaceSearcher;
import com.greenlink.shopcore.application.place.service.PlaceSearchService;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** 가상 데이터만 사용한다. */
@ExtendWith(MockitoExtension.class)
class PlaceSearchServiceTest {

    private static final String IP = "1.1.1.1";

    @Mock ShopBrandRepository brandRepository;
    @Mock PlaceSearcher searcher;
    @Mock SignupRateLimiter rateLimiter;
    @InjectMocks PlaceSearchService service;

    private static PlaceCandidate place(String name, String address, String sido, String sigungu) {
        return new PlaceCandidate(name, address, "", sido, sigungu, "");
    }

    private static void assertCode(Throwable t, ShopErrorCode code) {
        assertThat(t).isInstanceOfSatisfying(ShopBusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    void 검색어를_정리해_찾고_시도_시군구가_없는_결과는_빼고_3곳까지_준다() {
        given(rateLimiter.tryAcquire(Bucket.PLACE_SEARCH, IP)).willReturn(true);
        given(brandRepository.findBySlug("ai-flower")).willReturn(Optional.of(ShopBrand.of(1L, 7L, "AI flower", "ai-flower", null)));
        given(searcher.search("가상 호텔 예식장", 3)).willReturn(List.of(
            place("가상호텔", "서울 구로구 가상동 1", "서울", "구로구"),
            place("주소없음", "", "", ""),
            place("가상웨딩", "경기 수원시 권선구 가상로 2", "경기", "수원시"),
            place("가상홀", "인천 남동구 가상로 3", "인천", "남동구"),
            place("넷째", "서울 마포구 가상로 4", "서울", "마포구")));

        List<PlaceCandidate> result = service.search(" AI-Flower ", "  가상\t호텔\n 예식장 ", IP);

        assertThat(result).extracting(PlaceCandidate::name).containsExactly("가상호텔", "가상웨딩", "가상홀");
    }

    @Test
    void 빈_검색어와_100자_초과는_검색하지_않고_거부한다() {
        given(rateLimiter.tryAcquire(Bucket.PLACE_SEARCH, IP)).willReturn(true);

        assertCode(catchThrowable(() -> service.search("ai-flower", " \n ", IP)), ShopErrorCode.PLACE_QUERY_INVALID);
        assertCode(catchThrowable(() -> service.search("ai-flower", "가".repeat(101), IP)), ShopErrorCode.PLACE_QUERY_INVALID);
        verifyNoInteractions(searcher, brandRepository);
    }

    @Test
    void 한도를_넘으면_검색하지_않는다() {
        given(rateLimiter.tryAcquire(Bucket.PLACE_SEARCH, IP)).willReturn(false);

        assertCode(catchThrowable(() -> service.search("ai-flower", "가상 호텔", IP)), ShopErrorCode.PLACE_RATE_LIMITED);
        verifyNoInteractions(searcher, brandRepository);
    }

    @Test
    void 없는_브랜드는_검색하지_않고_404() {
        given(rateLimiter.tryAcquire(Bucket.PLACE_SEARCH, IP)).willReturn(true);
        given(brandRepository.findBySlug("none")).willReturn(Optional.empty());

        assertCode(catchThrowable(() -> service.search("none", "가상 호텔", IP)), ShopErrorCode.BRAND_NOT_FOUND);
        verifyNoInteractions(searcher);
    }

    @Test
    void 검색_결과가_없으면_빈_목록() {
        given(rateLimiter.tryAcquire(Bucket.PLACE_SEARCH, IP)).willReturn(true);
        given(brandRepository.findBySlug("ai-flower")).willReturn(Optional.of(ShopBrand.of(1L, 7L, "AI flower", "ai-flower", null)));
        given(searcher.search(anyString(), anyInt())).willReturn(List.of());

        assertThat(service.search("ai-flower", "가상 호텔", IP)).isEmpty();
        verify(searcher).search("가상 호텔", 3);
    }
}
