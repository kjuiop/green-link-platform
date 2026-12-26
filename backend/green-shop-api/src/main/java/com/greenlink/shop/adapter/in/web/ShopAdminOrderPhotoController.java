package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.DeliveryPhotoGroupResponse;
import com.greenlink.shop.adapter.in.web.dto.DeliveryPhotoResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.order.usecase.ShopOrderPhotoUseCase;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 주문 상세 배송완료 사진(#1123, T-011). 사진은 온우림에서 읽고 shop 에 저장하지 않는다. */
@RestController
@RequestMapping("/api/brands/{brandId}/orders")
public class ShopAdminOrderPhotoController {

    private final ShopOrderPhotoUseCase photoUseCase;

    public ShopAdminOrderPhotoController(ShopOrderPhotoUseCase photoUseCase) {
        this.photoUseCase = photoUseCase;
    }

    @GetMapping("/{orderId}/delivery-photos")
    public List<DeliveryPhotoResponse> deliveryPhotos(@PathVariable Long brandId, @PathVariable Long orderId,
                                                      @AuthenticationPrincipal ShopPrincipal principal) {
        return photoUseCase.deliveryPhotos(principal.toActor(), brandId, orderId).stream()
            .map(DeliveryPhotoResponse::from)
            .toList();
    }

    /** 발주(온우림 참조번호)별 배송완료 사진, 최근 발주부터(#1193). */
    @GetMapping("/{orderId}/delivery-photo-groups")
    public List<DeliveryPhotoGroupResponse> deliveryPhotoGroups(@PathVariable Long brandId, @PathVariable Long orderId,
                                                                @AuthenticationPrincipal ShopPrincipal principal) {
        return photoUseCase.deliveryPhotoGroups(principal.toActor(), brandId, orderId).stream()
            .map(DeliveryPhotoGroupResponse::from)
            .toList();
    }
}
