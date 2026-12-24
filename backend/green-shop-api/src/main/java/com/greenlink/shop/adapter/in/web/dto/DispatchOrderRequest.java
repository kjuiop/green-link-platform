package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.order.usecase.ShopOrderDispatchUseCase.DispatchCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 직원 발주 확정(#1107). lines: 주문 상품 줄(itemId)마다 고른 온우림 상품(판매 설정 id). version: 화면이 읽은 주문 버전.
 * similarAcknowledged: 진행 중인 비슷한 발주를 확인했다(#1109, 없으면 false).
 */
public record DispatchOrderRequest(@NotNull Long version, @NotNull Long vendorCompanyId,
                                   @NotEmpty @Size(max = 10) @Valid List<Line> lines, Boolean similarAcknowledged) {

    public record Line(@NotNull Long itemId, @NotNull Long productSettingId) {}

    public DispatchCommand toCommand() {
        return new DispatchCommand(version, vendorCompanyId,
            lines.stream().map(l -> new DispatchCommand.Line(l.itemId(), l.productSettingId())).toList(),
            Boolean.TRUE.equals(similarAcknowledged));
    }
}
