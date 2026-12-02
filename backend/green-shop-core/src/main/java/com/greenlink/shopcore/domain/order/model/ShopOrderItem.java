package com.greenlink.shopcore.domain.order.model;

import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

/** 접수 시점의 판매 설정을 복사한 품목 스냅샷. 이후 판매금액·원가가 바뀌어도 주문은 변하지 않는다. */
public class ShopOrderItem {

    public static final int MAX_QUANTITY = 99;

    private Long id;
    private Long saleSettingId;
    private Long onurimProductId;
    private Long vendorCompanyId;
    private String vendorName;
    private String name;
    private int quantity;
    private long unitPrice;
    private long onurimPrice;
    private long lineAmount;

    private ShopOrderItem() {}

    public static ShopOrderItem of(BrandSaleSetting setting, int quantity) {
        if (quantity < 1 || quantity > MAX_QUANTITY || setting.getSalePrice() == null) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_ITEM_INVALID);
        }
        ShopOrderItem item = new ShopOrderItem();
        item.saleSettingId = setting.getId();
        item.onurimProductId = setting.getOnurimProductId();
        item.vendorCompanyId = setting.getVendorCompanyId();
        item.vendorName = setting.getVendorName();
        item.name = setting.getName();
        item.quantity = quantity;
        item.unitPrice = setting.getSalePrice();
        item.onurimPrice = setting.getOnurimPrice();
        item.lineAmount = item.unitPrice * quantity;
        return item;
    }

    @SuppressWarnings("java:S107")
    public static ShopOrderItem restore(Long id, Long saleSettingId, Long onurimProductId, Long vendorCompanyId,
                                        String vendorName, String name, int quantity, long unitPrice,
                                        long onurimPrice, long lineAmount) {
        ShopOrderItem item = new ShopOrderItem();
        item.id = id;
        item.saleSettingId = saleSettingId;
        item.onurimProductId = onurimProductId;
        item.vendorCompanyId = vendorCompanyId;
        item.vendorName = vendorName;
        item.name = name;
        item.quantity = quantity;
        item.unitPrice = unitPrice;
        item.onurimPrice = onurimPrice;
        item.lineAmount = lineAmount;
        return item;
    }

    public Long getId() { return id; }
    public Long getSaleSettingId() { return saleSettingId; }
    public Long getOnurimProductId() { return onurimProductId; }
    public Long getVendorCompanyId() { return vendorCompanyId; }
    public String getVendorName() { return vendorName; }
    public String getName() { return name; }
    public int getQuantity() { return quantity; }
    public long getUnitPrice() { return unitPrice; }
    public long getOnurimPrice() { return onurimPrice; }
    public long getLineAmount() { return lineAmount; }
}
