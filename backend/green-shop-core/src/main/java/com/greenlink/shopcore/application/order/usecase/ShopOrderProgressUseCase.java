package com.greenlink.shopcore.application.order.usecase;

/** 온우림 진행 상태(수락·배송 완료·거절·취소) 가져오기. 실패해도 예외를 던지지 않는다(마지막 상태 유지). */
public interface ShopOrderProgressUseCase {

    /** 주문을 열 때: 발주 완료·미완료이고 마지막 확인 후 1분이 지났으면 온우림에 묻는다. */
    void refresh(Long orderId);

    /** 스케줄러: 진행 중인 주문을 한 번에 최대 100건 확인. 확인한 건수. */
    int refreshDue();
}
