package com.greenlink.shopcore.application.order.port;

import com.greenlink.shopcore.application.order.dto.OnurimOrderRequest;

/** 온우림 내부 발주 API. 같은 externalRef 는 온우림이 한 번만 만든다(멱등). */
public interface OnurimOrderGateway {

    /** 성공하면 온우림 주문 ID·번호. 실패는 {@link OnurimOrderException}. */
    Placed place(OnurimOrderRequest request);

    record Placed(Long orderId, String orderNumber) {}

    /** 온우림 진행 상태. 연결된 주문이 없으면(404) empty, 그 외 실패는 {@link OnurimOrderException}. */
    java.util.Optional<Status> status(String externalRef);

    /** status: PENDING·ACCEPTED·DELIVERED·REJECTED·CANCELLED. 시각은 없거나 읽지 못하면 null. */
    /** vendorName: 온우림 주문의 현재 수주사(거절 후 수주사를 바꾸면 달라진다). */
    record Status(String status, java.time.LocalDateTime acceptedAt, java.time.LocalDateTime completedAt, String vendorName) {
        public Status(String status, java.time.LocalDateTime acceptedAt, java.time.LocalDateTime completedAt) {
            this(status, acceptedAt, completedAt, null);
        }
    }

    /** 온우림 주문의 배송완료 사진(#1123, 올린 순서). 연결된 주문이 없으면(404) 빈 목록, 그 외 실패는 {@link OnurimOrderException}. */
    java.util.List<DeliveryPhoto> photos(String externalRef);

    /** type: STORE(매장)·SITE(현장). uploadedAt 은 읽지 못하면 null. */
    record DeliveryPhoto(Long id, String url, String type, boolean sentToCustomer, java.time.LocalDateTime uploadedAt) {}

    /** 거절된 주문을 다시 발주할 수 있는 수주사(#1072). totalAmount = 발주사가 내는 금액(수수료 포함), difference = 지금 대비. */
    java.util.List<VendorCandidate> vendorCandidates(String externalRef, String sido, String sigungu);

    record VendorCandidate(Long companyId, String companyName, long totalAmount, long difference) {}

    /** 거절된 주문의 수주사를 바꿔 발주대기로(#1072). 실패는 {@link OnurimOrderException}(포인트 부족 code=POINT_001 등). */
    void reassign(String externalRef, Long vendorCompanyId, long expectedTotalAmount, String sido, String sigungu);

    /**
     * 발주된 주문의 배송지·빈소/호실 수정(#1196). 온우림이 주문 수정 이력을 남기고, 수락된 주문이면 꽃집에 팩스를 다시 보낸다.
     * placeName: 빈 문자열이면 온우림 장소명을 비운다. actorAdminId: 고친 담당자(온우림 계정) — 온우림 이력 작업자(#1198).
     * 실패는 {@link OnurimOrderException}(배송완료·취소 code=SHOPSVC_009 등).
     */
    void updateDelivery(String externalRef, String address, String addressDetail, String placeName, Long actorAdminId);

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
