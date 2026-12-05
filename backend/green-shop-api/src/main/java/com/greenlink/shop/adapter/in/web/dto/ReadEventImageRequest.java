package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** image: 순수 base64(JPEG·PNG·WEBP, 풀었을 때 3MB 이하 — 형식·크기는 서비스에서 확인). text: 함께 보낸 문구(선택). */
public record ReadEventImageRequest(@NotBlank @Size(max = 4_194_304) String image, @Size(max = 2000) String text) {

    @Override
    public String toString() {
        return "ReadEventImageRequest[imageLength=" + (image == null ? 0 : image.length())
            + ", textLength=" + (text == null ? 0 : text.length()) + "]";
    }
}
