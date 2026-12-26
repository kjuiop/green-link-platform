package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.order.usecase.ShopOrderPhotoUseCase.PhotoGroup;

import java.util.List;

/** 발주(온우림 참조번호)별 배송완료 사진(#1193). onurimOrderNumber 는 지금 연결된 발주(current)만 있다. */
public record DeliveryPhotoGroupResponse(String ref, boolean current, String onurimOrderNumber,
                                         List<DeliveryPhotoResponse> photos) {

    public static DeliveryPhotoGroupResponse from(PhotoGroup g) {
        return new DeliveryPhotoGroupResponse(g.ref(), g.current(), g.onurimOrderNumber(),
            g.photos().stream().map(DeliveryPhotoResponse::from).toList());
    }
}
