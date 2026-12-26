package com.greenlink.core.application.shopservice.usecase;

import com.greenlink.core.application.shopservice.dto.ShopOrderResult;

/** shop 에서 고친 배송지·빈소/호실을 온우림 주문에 반영한다(#1196). */
public interface UpdateShopOrderDeliveryUseCase {

    /**
     * 배송완료·취소 전 주문만(ORDER_NOT_EDITABLE). 배송지·빈소 외 값은 그대로 두고 화면 수정과 같은 경로로 저장한다 —
     * 주문 이력(수정)이 남고, 수주업체가 수락한 주문이면 주문서 팩스를 다시 보낸다. placeName 이 null 이면 그대로 둔다.
     */
    /** actorAdminId: 샵어드민 담당자(온우림 계정). 그 발주사 소속·슈퍼관리자면 이력 작업자로 남는다(#1198), 아니면 작업자 없이 */
    ShopOrderResult updateDelivery(String externalRef, String address, String addressDetail, String placeName,
                                   Long actorAdminId);
}
