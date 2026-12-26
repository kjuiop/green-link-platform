package com.greenlink.admin.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** shop 배송지·빈소 수정(#1196). placeName 이 null 이면 온우림 값을 그대로 둔다. */
public record ShopUpdateDeliveryRequest(@NotBlank @Size(max = 255) String address,
                                        @Size(max = 255) String addressDetail,
                                        @Size(max = 255) String placeName) {}
