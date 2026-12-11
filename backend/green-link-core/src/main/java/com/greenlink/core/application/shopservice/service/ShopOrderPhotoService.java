package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.shopservice.dto.ShopOrderPhotoResult;
import com.greenlink.core.application.shopservice.usecase.GetShopOrderPhotosUseCase;
import com.greenlink.core.domain.order.model.Order;
import com.greenlink.core.domain.order.port.OrderRepository;
import com.greenlink.core.domain.photo.model.Photo;
import com.greenlink.core.domain.photo.port.PhotoRepository;
import com.greenlink.core.domain.shopservice.model.ShopOrderLink;
import com.greenlink.core.domain.shopservice.port.ShopOrderLinkRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.shopservice.ShopServiceErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

/** shop(green-shop-api)이 주문 상세에서 보는 배송완료 사진(#1123). 회사·브랜드 범위는 shop 이 먼저 확인한다. */
@Service
@Transactional(readOnly = true)
public class ShopOrderPhotoService implements GetShopOrderPhotosUseCase {

    private final ShopOrderLinkRepository linkRepository;
    private final OrderRepository orderRepository;
    private final PhotoRepository photoRepository;
    private final ShopOrderingCompanyAllowlist allowlist;

    public ShopOrderPhotoService(ShopOrderLinkRepository linkRepository, OrderRepository orderRepository,
                                 PhotoRepository photoRepository, ShopOrderingCompanyAllowlist allowlist) {
        this.linkRepository = linkRepository;
        this.orderRepository = orderRepository;
        this.photoRepository = photoRepository;
        this.allowlist = allowlist;
    }

    @Override
    public List<ShopOrderPhotoResult> getPhotos(String externalRef) {
        ShopOrderLink link = linkRepository.findByExternalRef(externalRef)
                .filter(l -> allowlist.contains(l.getOrderingCompanyId()))
                .orElseThrow(() -> new BusinessException(ShopServiceErrorCode.ORDER_NOT_FOUND));
        Order order = orderRepository.findById(link.getOrderId())
                .filter(o -> !o.isDeleted())
                .orElseThrow(() -> new BusinessException(ShopServiceErrorCode.ORDER_NOT_FOUND));

        return photoRepository.findAllByOrderId(order.getId()).stream()
                .sorted(Comparator.comparing(Photo::getId))
                .map(p -> new ShopOrderPhotoResult(p.getId(), p.getPhotoUrl(), p.getPhotoType().name(),
                        p.isSendToCustomer(), p.getUploadedAt()))
                .toList();
    }
}
