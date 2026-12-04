package com.greenlink.shopcore.application.place.usecase;

import com.greenlink.shopcore.application.place.dto.PlaceCandidate;

import java.util.List;

public interface PlaceSearchUseCase {

    /** 장소 이름으로 주소 후보를 최대 3곳 찾는다. clientKey: IP(시간당 횟수 제한). */
    List<PlaceCandidate> search(String slug, String query, String clientKey);
}
