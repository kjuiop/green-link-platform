package com.greenlink.shopcore.application.ai.port;

import com.greenlink.shopcore.application.ai.dto.EventReadResult;

import java.util.Optional;

/** 부고·청첩 읽기 결과 보관. key 는 호출자가 회사 ID 를 포함해 만든 해시 키. 만료된 항목은 돌려주지 않는다. */
public interface EventReadCache {

    Optional<EventReadResult> get(String key);

    void put(String key, EventReadResult result);
}
