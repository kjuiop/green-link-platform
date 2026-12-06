package com.greenlink.core.domain.shopservice.model;

public class ShopOrderLink {

    private Long id;
    private String externalRef;
    private Long orderId;
    private Long orderingCompanyId;

    private ShopOrderLink() {}

    public static ShopOrderLink create(String externalRef, Long orderId, Long orderingCompanyId) {
        ShopOrderLink l = new ShopOrderLink();
        l.externalRef = externalRef;
        l.orderId = orderId;
        l.orderingCompanyId = orderingCompanyId;
        return l;
    }

    public static ShopOrderLink of(Long id, String externalRef, Long orderId, Long orderingCompanyId) {
        ShopOrderLink l = create(externalRef, orderId, orderingCompanyId);
        l.id = id;
        return l;
    }

    public Long getId() { return id; }
    public String getExternalRef() { return externalRef; }
    public Long getOrderId() { return orderId; }
    public Long getOrderingCompanyId() { return orderingCompanyId; }
}
