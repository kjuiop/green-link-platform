package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.DeliveryPhoto;

import java.time.LocalDateTime;

/** type: STORE(매장)·SITE(현장). sentToCustomer: 수주사가 고객 발송용으로 고른 사진. */
public record DeliveryPhotoResponse(Long id, String url, String type, boolean sentToCustomer, LocalDateTime uploadedAt) {

    public static DeliveryPhotoResponse from(DeliveryPhoto p) {
        return new DeliveryPhotoResponse(p.id(), p.url(), p.type(), p.sentToCustomer(), p.uploadedAt());
    }
}
