package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.PlaceSearchRequest;
import com.greenlink.shop.adapter.in.web.dto.PlaceSearchResponse;
import com.greenlink.shopcore.application.place.usecase.PlaceSearchUseCase;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ShopCustomerPlaceController {

    private final PlaceSearchUseCase placeSearchUseCase;
    private final ClientIpResolver clientIp;

    public ShopCustomerPlaceController(PlaceSearchUseCase placeSearchUseCase, ClientIpResolver clientIp) {
        this.placeSearchUseCase = placeSearchUseCase;
        this.clientIp = clientIp;
    }

    /** 장소 이름(예: 신도림 라마다호텔 예식장)으로 주소 후보를 찾는다. 검색어가 URL·접근 로그에 남지 않게 POST 로 받는다. */
    @PostMapping("/api/shop/brands/{slug}/places/search")
    public PlaceSearchResponse search(@PathVariable String slug, @Valid @RequestBody PlaceSearchRequest request,
                                      HttpServletRequest http) {
        return PlaceSearchResponse.from(placeSearchUseCase.search(slug, request.query(), clientIp.resolve(http)));
    }
}
