package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.place.dto.PlaceCandidate;

import java.util.List;

/** 장소 후보. 고객이 고르면 주소·시도·시군구를 채운다. */
public record PlaceSearchResponse(List<Place> places) {

    public record Place(String name, String address, String roadAddress, String sido, String sigungu) {}

    public static PlaceSearchResponse from(List<PlaceCandidate> candidates) {
        return new PlaceSearchResponse(candidates.stream()
            .map(c -> new Place(c.name(), c.address(), c.roadAddress(), c.sido(), c.sigungu())).toList());
    }
}
