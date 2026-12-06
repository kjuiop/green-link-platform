package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 관리자 포인트 지급(+)·차감(−). 사유 필수. */
public record AdjustPointRequest(@Min(-10_000_000) @Max(10_000_000) long amount,
                                 @NotBlank @Size(max = 200) String reason) {
}
