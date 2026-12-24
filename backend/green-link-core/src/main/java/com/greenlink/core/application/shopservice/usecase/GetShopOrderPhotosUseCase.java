package com.greenlink.core.application.shopservice.usecase;

import com.greenlink.core.application.shopservice.dto.ShopOrderPhotoResult;

import java.util.List;

public interface GetShopOrderPhotosUseCase {
    /** shop 이 발주한 온우림 주문의 배송완료 사진(올린 순서). 연결이 없거나 허용되지 않은 발주사면 ORDER_NOT_FOUND. */
    List<ShopOrderPhotoResult> getPhotos(String externalRef);
}
