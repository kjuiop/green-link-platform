package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.order.dto.PlaceOrderCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public record PlaceOrderRequest(
    @NotBlank @Size(max = 50) String ordererName,
    @NotBlank @Size(max = 20) String ordererPhone,
    @NotBlank @Size(max = 50) String receiverName,
    @Size(max = 20) String receiverPhone,
    @NotBlank @Size(max = 200) String deliveryAddress,
    @Size(max = 200) String deliveryAddressDetail,
    @NotNull LocalDateTime deliveryAt,
    @Size(max = 100) String ribbonLeft,
    @Size(max = 100) String ribbonRight,
    @Size(max = 100) String placeName,
    @Size(max = 20) String sido,
    @Size(max = 30) String sigungu,
    @Size(max = 20) String eventKind,
    @Size(max = 500) String memo,
    @NotEmpty @Size(max = 10) List<@Valid @NotNull Item> items
) {
    public record Item(@NotNull Long productId, @Min(1) @Max(99) int quantity) {}

    public PlaceOrderCommand toCommand() {
        return new PlaceOrderCommand(ordererName, ordererPhone, receiverName, receiverPhone, deliveryAddress,
            deliveryAddressDetail, deliveryAt, ribbonLeft, ribbonRight, placeName, sido, sigungu, eventKind, memo,
            items.stream().map(i -> new PlaceOrderCommand.Line(i.productId(), i.quantity())).toList());
    }

    @Override
    public String toString() {
        return "PlaceOrderRequest[items=" + (items == null ? 0 : items.size()) + "]";
    }
}
