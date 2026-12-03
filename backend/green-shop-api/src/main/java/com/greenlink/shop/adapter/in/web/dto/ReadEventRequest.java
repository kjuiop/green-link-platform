package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReadEventRequest(@NotBlank @Size(max = 2000) String text) {

    @Override
    public String toString() {
        return "ReadEventRequest[textLength=" + (text == null ? 0 : text.length()) + "]";
    }
}
