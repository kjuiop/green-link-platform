package com.greenlink.shopcore.application.place.dto;

/** 장소 검색 후보. sido·sigungu 는 주소 첫 두 토큰(예: 서울 / 구로구). category 는 검색 제공자의 분류 원문. */
public record PlaceCandidate(String name, String address, String roadAddress, String sido, String sigungu,
                             String category) {
}
