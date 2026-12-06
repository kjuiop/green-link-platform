package com.greenlink.shop.adapter.out.persistence.order;

import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "shop_order_items")
public class ShopOrderItemJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private ShopOrderJpaEntity order;

    @Column(name = "sale_setting_id", nullable = false)
    private Long saleSettingId;

    @Column(name = "onurim_product_id", nullable = false)
    private Long onurimProductId;

    @Column(name = "vendor_company_id", nullable = false)
    private Long vendorCompanyId;

    @Column(name = "vendor_name", nullable = false, length = 100)
    private String vendorName;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false)
    private long unitPrice;

    @Column(name = "onurim_price", nullable = false)
    private long onurimPrice;

    @Column(name = "line_amount", nullable = false)
    private long lineAmount;

    protected ShopOrderItemJpaEntity() {}

    static ShopOrderItemJpaEntity from(ShopOrderJpaEntity order, ShopOrderItem i) {
        ShopOrderItemJpaEntity e = new ShopOrderItemJpaEntity();
        e.order = order;
        e.saleSettingId = i.getSaleSettingId();
        e.onurimProductId = i.getOnurimProductId();
        e.vendorCompanyId = i.getVendorCompanyId();
        e.vendorName = i.getVendorName();
        e.name = i.getName();
        e.quantity = i.getQuantity();
        e.unitPrice = i.getUnitPrice();
        e.onurimPrice = i.getOnurimPrice();
        e.lineAmount = i.getLineAmount();
        return e;
    }

    ShopOrderItem toDomain() {
        return ShopOrderItem.restore(id, saleSettingId, onurimProductId, vendorCompanyId, vendorName, name,
            quantity, unitPrice, onurimPrice, lineAmount);
    }
}
