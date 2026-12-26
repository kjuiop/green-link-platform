package com.greenlink.shopcore.application.order.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.DeliveryPhoto;

import java.util.List;

/** 주문 상세의 온우림 배송완료 사진(#1123, T-011). 사진은 shop 에 저장하지 않고 볼 때마다 온우림에서 읽는다. */
public interface ShopOrderPhotoUseCase {

    /** 온우림에 발주된 적 없는 주문은 빈 목록. 온우림 실패는 ORDER_PHOTOS_UNAVAILABLE. */
    List<DeliveryPhoto> deliveryPhotos(ManagementActor actor, Long brandId, Long orderId);

    /**
     * 발주(온우림 참조번호)별 배송완료 사진, 최근 발주부터(#1193). 다시 발주한 주문은 이전 발주 사진도 따로 묶는다.
     * current: 지금 연결된 발주(onurimOrderNumber 는 이것만 안다). 온우림 실패는 ORDER_PHOTOS_UNAVAILABLE.
     */
    List<PhotoGroup> deliveryPhotoGroups(ManagementActor actor, Long brandId, Long orderId);

    record PhotoGroup(String ref, boolean current, String onurimOrderNumber, List<DeliveryPhoto> photos) {}
}
