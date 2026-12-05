package com.greenlink.shop.adapter.out.place;

import com.greenlink.shopcore.application.sitesetting.dto.SiteSettingTestResult;
import com.greenlink.shopcore.application.sitesetting.port.SiteSettingTester;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.http.HttpClient;
import java.net.http.HttpResponse;

/** 사이트 설정 [연결 확인]: 저장된 카카오 REST 키로 테스트 검색을 한 번 한다. 결과는 캐시하지 않는다. */
@Component
class KakaoRestKeyTester implements SiteSettingTester {

    static final String TEST_QUERY = "서울시청";

    private final HttpClient http;

    @Autowired
    KakaoRestKeyTester() {
        this(KakaoLocalPlaceSearcher.newHttpClient());
    }

    KakaoRestKeyTester(HttpClient http) {
        this.http = http;
    }

    @Override
    public SiteSettingKey key() {
        return SiteSettingKey.KAKAO_REST_API_KEY;
    }

    @Override
    public SiteSettingTestResult test(String value) {
        try {
            HttpResponse<String> response = KakaoLocalPlaceSearcher.send(http, value, TEST_QUERY, 1);
            return result(response.statusCode());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new SiteSettingTestResult(false, "카카오 응답이 없어요. 잠시 후 다시 확인해 주세요.");
        } catch (Exception e) {
            return new SiteSettingTestResult(false, "카카오에 연결하지 못했어요. 잠시 후 다시 확인해 주세요.");
        }
    }

    static SiteSettingTestResult result(int status) {
        return switch (status) {
            case 200 -> new SiteSettingTestResult(true, "연결됐어요. 장소 검색을 쓸 수 있어요.");
            case 401 -> new SiteSettingTestResult(false, "키가 올바르지 않아요. REST API 키인지 확인해 주세요.");
            case 403 -> new SiteSettingTestResult(false, "카카오 개발자 콘솔에서 카카오맵(로컬) 사용 설정을 켜 주세요.");
            case 429 -> new SiteSettingTestResult(false, "카카오 사용량 한도를 넘었어요. 잠시 후 다시 확인해 주세요.");
            default -> new SiteSettingTestResult(false, "카카오 응답이 올바르지 않아요 (" + status + ").");
        };
    }
}
