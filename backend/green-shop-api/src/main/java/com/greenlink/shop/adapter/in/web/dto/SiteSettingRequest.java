package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.Size;

/** value 가 비었거나 null 이면 삭제. */
public record SiteSettingRequest(@Size(max = 500) String value) {

    @Override
    public String toString() {
        return "SiteSettingRequest[value=****]";
    }
}
