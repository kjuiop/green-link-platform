package com.greenlink.shopcore.domain.order.model;

import java.time.LocalDateTime;

public record ShopOrderDetails(String ordererName, String ordererPhone, String receiverName, String receiverPhone,
                               String deliveryAddress, String deliveryAddressDetail, LocalDateTime deliveryAt,
                               String ribbonLeft, String ribbonRight) {
}
