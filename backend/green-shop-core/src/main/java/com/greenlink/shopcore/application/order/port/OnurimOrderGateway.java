package com.greenlink.shopcore.application.order.port;

import com.greenlink.shopcore.application.order.dto.OnurimOrderRequest;

/** 온우림 내부 발주 API. 같은 externalRef 는 온우림이 한 번만 만든다(멱등). */
public interface OnurimOrderGateway {

    /** 성공하면 온우림 주문 ID·번호. 실패는 {@link OnurimOrderException}. */
    Placed place(OnurimOrderRequest request);

    record Placed(Long orderId, String orderNumber) {}

    /** retryable: 연결 실패·온우림 장애(5xx·429)처럼 다시 해 볼 만한 실패. code 는 온우림 오류 코드(SHOPSVC_xxx), 없으면 null. */
    class OnurimOrderException extends RuntimeException {
        private final boolean retryable;
        private final String code;

        public OnurimOrderException(boolean retryable, String code, String message) {
            super(message);
            this.retryable = retryable;
            this.code = code;
        }

        public boolean isRetryable() { return retryable; }
        public String getCode() { return code; }
    }
}
