package com.greenlink.shopcore.application.ai.port;

import com.greenlink.shopcore.application.ai.dto.EventPage;

import java.util.Optional;

public interface EventPageReader {

    /** 부고·청첩 링크를 가져와 읽는다. 허용하지 않는 주소이거나 가져오지 못하면 empty (예외를 던지지 않는다). */
    Optional<EventPage> read(String url);
}
