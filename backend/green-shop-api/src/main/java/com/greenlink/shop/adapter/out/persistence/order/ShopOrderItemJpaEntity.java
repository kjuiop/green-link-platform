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

    /** 직접 입력 상품은 판매 설정·온우림 상품·수주사·참고 발주가가 없다. 기존 NOT NULL 은 backend/sql/1079 로 푼다 */
    @Column(name = "sale_setting_id")
    private Long saleSettingId;

    @Column(name = "onurim_product_id")
    private Long onurimProductId;

    @Column(name = "vendor_company_id")
    private Long vendorCompanyId;

    @Column(name = "vendor_name", length = 100)
    private String vendorName;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false)
    private long unitPrice;

    @Column(name = "onurim_price")
    private Long onurimPrice;

    @Column(length = 100)
    private String spec;

    @Column(name = "line_amount", nullable = false)
    private long lineAmount;

    /** 자체 상품 줄(#1099). 이름·규격·단가는 위 컬럼에 스냅샷 */
    @Column(name = "own_product_id")
    private Long ownProductId;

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
        e.spec = i.getSpec();
        e.lineAmount = i.getLineAmount();
        e.ownProductId = i.getOwnProductId();
        return e;
    }

    ShopOrderItem toDomain() {
        return ShopOrderItem.restore(id, saleSettingId, onurimProductId, vendorCompanyId, vendorName, name, spec,
            quantity, unitPrice, onurimPrice, lineAmount, ownProductId);
    }
}
