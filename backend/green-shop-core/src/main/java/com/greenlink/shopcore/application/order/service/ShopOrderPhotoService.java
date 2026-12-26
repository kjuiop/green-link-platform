package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.DeliveryPhoto;
import com.greenlink.shopcore.application.order.usecase.ShopOrderPhotoUseCase;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 배송완료 사진 조회(#1123). 온우림 HTTP 호출만 하므로 트랜잭션을 두지 않는다(외부 호출은 트랜잭션 밖).
 * 회사·브랜드 범위는 여기서 확인하고, 온우림은 내부 시크릿·허용 발주사로만 막는다.
 */
@Service
public class ShopOrderPhotoService implements ShopOrderPhotoUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderPhotoService.class);

    private final ShopOrderRepository orderRepository;
    private final OnurimOrderGateway gateway;
    private final BrandAccessUseCase brandAccess;

    public ShopOrderPhotoService(ShopOrderRepository orderRepository, OnurimOrderGateway gateway,
                                 BrandAccessUseCase brandAccess) {
        this.orderRepository = orderRepository;
        this.gateway = gateway;
        this.brandAccess = brandAccess;
    }

    @Override
    public List<DeliveryPhoto> deliveryPhotos(ManagementActor actor, Long brandId, Long orderId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        ShopOrder order = orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        if (order.getHandOff() == null || order.getHandOff().onurimOrderId() == null) {
            return List.of();
        }
        return photosOf(order, order.getOnurimRef());
    }

    @Override
    public List<PhotoGroup> deliveryPhotoGroups(ManagementActor actor, Long brandId, Long orderId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        ShopOrder order = orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        String currentRef = order.getOnurimRef();
        return order.onurimRefs().stream()
            .map(ref -> {
                boolean current = ref.equals(currentRef);
                return new PhotoGroup(ref, current, current ? order.getHandOff().onurimOrderNumber() : null,
                    photosOf(order, ref));
            })
            .toList();
    }

    private List<DeliveryPhoto> photosOf(ShopOrder order, String ref) {
        try {
            return gateway.photos(ref).stream()
                .filter(p -> p.url() != null && p.url().startsWith("https://"))
                .toList();
        } catch (OnurimOrderGateway.OnurimOrderException e) {
            log.warn("shop.order.photos.failed orderNo={} ref={} code={} reason={}", order.getOrderNo(), ref, e.getCode(),
                e.getMessage());
            throw new ShopBusinessException(ShopErrorCode.ORDER_PHOTOS_UNAVAILABLE);
        }
    }
}
