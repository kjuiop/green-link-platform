package com.greenlink.admin.adapter.in.web.dto;

import com.greenlink.core.application.shopservice.dto.PlaceShopOrderCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ShopServiceOrderRequest(
        @NotBlank @Size(max = 100) String externalRef,
        @NotNull Long orderingCompanyId,
        @NotNull Long vendorCompanyId,
        @NotEmpty @Valid List<Item> items,
        @Min(0) Long expectedTotalAmount,
        @NotBlank String sido,
        @NotBlank String sigungu,
        @NotBlank String deliveryDate,
        String deliveryTimeType,
        String deliveryTimeHour,
        String deliveryTimeMinute,
        String deliveryTimeCustom,
        @NotBlank String address,
        String addressDetail,
        String eventType,
        String placeName,
        String roomName,
        String eventInfo,
        String ribbonLeft,
        String ribbonRight,
        String ribbonExtras,
        @NotBlank String ordererName,
        @NotBlank String ordererPhone,
        @NotBlank String recipientName,
        @NotBlank String recipientPhone,
        Boolean sendPhotoToOrderer,
        Boolean sendPhotoToRecipient,
        String vendorMemo
) {
    public record Item(@NotNull Long productId, @Min(1) int quantity) {}

    public PlaceShopOrderCommand toCommand() {
        return new PlaceShopOrderCommand(
                externalRef, orderingCompanyId, vendorCompanyId,
                items.stream().map(i -> new PlaceShopOrderCommand.Item(i.productId(), i.quantity())).toList(),
                expectedTotalAmount, sido, sigungu,
                deliveryDate, deliveryTimeType, deliveryTimeHour, deliveryTimeMinute, deliveryTimeCustom,
                address, addressDetail, eventType, placeName, roomName, eventInfo,
                ribbonLeft, ribbonRight, ribbonExtras,
                ordererName, ordererPhone, recipientName, recipientPhone,
                Boolean.TRUE.equals(sendPhotoToOrderer), Boolean.TRUE.equals(sendPhotoToRecipient), vendorMemo);
    }
}
