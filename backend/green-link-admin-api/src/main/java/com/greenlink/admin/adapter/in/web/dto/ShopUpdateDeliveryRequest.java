package com.greenlink.admin.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * shop 배송지·빈소 수정(#1196). placeName 이 null 이면 온우림 값을 그대로 둔다.
 * actorAdminId: 고친 샵어드민 담당자(온우림 계정) — 이력 작업자(#1198), 없으면 작업자 없이.
 */
public record ShopUpdateDeliveryRequest(@NotBlank @Size(max = 255) String address,
                                        @Size(max = 255) String addressDetail,
                                        @Size(max = 255) String placeName,
                                        Long actorAdminId) {}
