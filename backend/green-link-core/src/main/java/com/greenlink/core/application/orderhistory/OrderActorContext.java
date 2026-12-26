package com.greenlink.core.application.orderhistory;

import java.util.function.Supplier;

/**
 * 로그인 없이 들어온 요청(샵어드민 내부 API, #1198)에서 주문 이력의 작업자·표시를 정해 주는 범위.
 * 호출 스레드 안에서만 유효하고 끝나면 지운다. adminId 가 null 이면 작업자는 비우고 note 만 붙인다.
 * 작업자 검증(발주사 소속 등)은 부르는 쪽 책임 — 여기서는 받은 값을 그대로 쓴다.
 */
public final class OrderActorContext {

    public record Actor(Long adminId, String note) {}

    private static final ThreadLocal<Actor> CURRENT = new ThreadLocal<>();

    private OrderActorContext() {}

    public static <T> T runAs(Long adminId, String note, Supplier<T> work) {
        Actor previous = CURRENT.get();
        CURRENT.set(new Actor(adminId, note));
        try {
            return work.get();
        } finally {
            if (previous == null) CURRENT.remove();
            else CURRENT.set(previous);
        }
    }

    /** 지금 범위의 작업자. 범위 밖이면 null */
    public static Actor current() {
        return CURRENT.get();
    }
}
