package com.greenlink.core.domain.order.model;

/**
 * 발주 등록 요청 고유키(Idempotency-Key). 같은 키로 다시 온 요청은 새 주문을 만들지 않고 이 주문을 돌려준다.
 * 키는 주문 생성과 같은 트랜잭션에서 저장된다 → 주문이 롤백되면 키도 남지 않는다.
 */
public class OrderRequestKey {

    private Long id;
    private String requestKey;
    private Long orderId;
    private Long orderingCompanyId;

    private OrderRequestKey() {}

    public static OrderRequestKey create(String requestKey, Long orderId, Long orderingCompanyId) {
        OrderRequestKey k = new OrderRequestKey();
        k.requestKey = requestKey;
        k.orderId = orderId;
        k.orderingCompanyId = orderingCompanyId;
        return k;
    }

    public static OrderRequestKey of(Long id, String requestKey, Long orderId, Long orderingCompanyId) {
        OrderRequestKey k = create(requestKey, orderId, orderingCompanyId);
        k.id = id;
        return k;
    }

    public Long getId() { return id; }
    public String getRequestKey() { return requestKey; }
    public Long getOrderId() { return orderId; }
    public Long getOrderingCompanyId() { return orderingCompanyId; }
}
