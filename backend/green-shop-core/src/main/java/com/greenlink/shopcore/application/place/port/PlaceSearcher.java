package com.greenlink.shopcore.application.place.port;

import com.greenlink.shopcore.application.place.dto.PlaceCandidate;

import java.util.List;

/** 장소 키워드 검색. 키 없음·장애·타임아웃이면 빈 목록(예외를 던지지 않음) → 고객이 지역을 직접 고른다. */
public interface PlaceSearcher {

    List<PlaceCandidate> search(String query, int size);
}
