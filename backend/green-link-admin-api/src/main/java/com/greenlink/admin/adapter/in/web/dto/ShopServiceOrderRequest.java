package com.greenlink.admin.adapter.in.web.dto;

import com.greenlink.core.application.shopservice.dto.PlaceShopOrderCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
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
        @NotEmpty @Size(max = 20) @Valid List<Item> items,
        @Min(0) Long expectedTotalAmount,
        @NotBlank @Size(max = 50) String sido,
        @NotBlank @Size(max = 50) String sigungu,
        @NotBlank @Size(max = 16) String deliveryDate,
        @NotBlank @Size(max = 20) String deliveryTimeType,
        @Size(max = 5) String deliveryTimeHour,
        @Size(max = 5) String deliveryTimeMinute,
        @Size(max = 100) String deliveryTimeCustom,
        @NotBlank @Size(max = 255) String address,
        @Size(max = 255) String addressDetail,
        @Size(max = 20) String eventType,
        @Size(max = 100) String placeName,
        @Size(max = 100) String roomName,
        @Size(max = 255) String eventInfo,
        @Size(max = 100) String ribbonLeft,
        @Size(max = 100) String ribbonRight,
        @Size(max = 2000) String ribbonExtras,
        @NotBlank @Size(max = 50) String ordererName,
        @NotBlank @Size(max = 20) String ordererPhone,
        @NotBlank @Size(max = 50) String recipientName,
        @Size(max = 20) String recipientPhone,
        Boolean sendPhotoToOrderer,
        Boolean sendPhotoToRecipient,
        @Size(max = 20) String messageSchedule,
        @Size(max = 5) String scheduledMessageHour,
        @Size(max = 5) String scheduledMessageMinute,
        @Size(max = 500) String vendorMemo
) {
    public record Item(@NotNull Long productId, @Min(1) @Max(999) int quantity) {}

    public PlaceShopOrderCommand toCommand() {
        return new PlaceShopOrderCommand(
                externalRef, orderingCompanyId, vendorCompanyId,
                items.stream().map(i -> new PlaceShopOrderCommand.Item(i.productId(), i.quantity())).toList(),
                expectedTotalAmount, sido, sigungu,
                deliveryDate, deliveryTimeType, deliveryTimeHour, deliveryTimeMinute, deliveryTimeCustom,
                address, addressDetail, eventType, placeName, roomName, eventInfo,
                ribbonLeft, ribbonRight, ribbonExtras,
                ordererName, ordererPhone, recipientName, recipientPhone,
                Boolean.TRUE.equals(sendPhotoToOrderer), Boolean.TRUE.equals(sendPhotoToRecipient),
                messageSchedule, scheduledMessageHour, scheduledMessageMinute, vendorMemo);
    }
}
