package com.greenlink.shopcore.application.order.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.DeliveryPhoto;

import java.util.List;

/** 주문 상세의 온우림 배송완료 사진(#1123, T-011). 사진은 shop 에 저장하지 않고 볼 때마다 온우림에서 읽는다. */
public interface ShopOrderPhotoUseCase {

    /** 온우림에 발주된 적 없는 주문은 빈 목록. 온우림 실패는 ORDER_PHOTOS_UNAVAILABLE. */
    List<DeliveryPhoto> deliveryPhotos(ManagementActor actor, Long brandId, Long orderId);
}
