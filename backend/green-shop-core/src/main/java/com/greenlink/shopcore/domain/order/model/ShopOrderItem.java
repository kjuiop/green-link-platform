package com.greenlink.shopcore.domain.order.model;

import com.greenlink.shopcore.domain.ownproduct.model.OwnProduct;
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
    /** 참고 발주가(온우림 금액) 스냅샷. 직접 입력 상품은 null */
    private Long onurimPrice;
    /** 규격(대·특대·3단 등). 직접 입력 상품에서 쓴다 */
    private String spec;
    private long lineAmount;
    /** 자체 상품(#1099)에서 고른 줄. 이름·규격·단가는 접수 때 값 그대로(스냅샷) */
    private Long ownProductId;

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

    public static final int NAME_MAX = 200;
    public static final int SPEC_MAX = 100;
    public static final long UNIT_PRICE_MAX = 100_000_000L;

    /**
     * 직원 접수: 판매 설정 상품. 판매단가는 직원이 바꿀 수 있다(null 이면 지금 판매가). 숨긴 상품도 접수할 수 있다.
     * 판매 설정 이름·온우림 상품·수주사·참고 발주가는 지금 값으로 스냅샷.
     */
    public static ShopOrderItem of(BrandSaleSetting setting, int quantity, Long unitPrice) {
        Long price = unitPrice != null ? unitPrice : setting.getSalePrice();
        if (price == null || price < 0 || price > UNIT_PRICE_MAX || quantity < 1 || quantity > MAX_QUANTITY) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
        }
        ShopOrderItem item = new ShopOrderItem();
        item.saleSettingId = setting.getId();
        item.onurimProductId = setting.getOnurimProductId();
        item.vendorCompanyId = setting.getVendorCompanyId();
        item.vendorName = setting.getVendorName();
        item.name = setting.getName();
        item.quantity = quantity;
        item.unitPrice = price;
        item.onurimPrice = setting.getOnurimPrice();
        item.lineAmount = price * quantity;
        return item;
    }

    /** 직원 접수: 목록에 없는 상품을 직접 입력(상품명·규격·판매단가). 온우림 상품·수주사 없음 */
    public static ShopOrderItem direct(String name, String spec, int quantity, long unitPrice) {
        String n = name == null ? "" : name.trim();
        String sp = spec == null ? "" : spec.trim();
        if (n.isEmpty() || n.length() > NAME_MAX || sp.length() > SPEC_MAX
            || quantity < 1 || quantity > MAX_QUANTITY || unitPrice < 0 || unitPrice > UNIT_PRICE_MAX) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
        }
        ShopOrderItem item = new ShopOrderItem();
        item.name = n;
        item.spec = sp.isEmpty() ? null : sp;
        item.quantity = quantity;
        item.unitPrice = unitPrice;
        item.lineAmount = unitPrice * quantity;
        return item;
    }

    /**
     * 직원 접수: 자체 상품(#1099). 상품명·규격은 지금 값으로 스냅샷, 판매단가는 직원이 바꿀 수 있다(null 이면 지금 판매가).
     * 온우림 상품·수주사가 없어 발주 때는 직접 입력 상품처럼 다룬다.
     */
    public static ShopOrderItem own(OwnProduct product, int quantity, Long unitPrice) {
        long price = unitPrice != null ? unitPrice : product.getSalePrice();
        ShopOrderItem item = direct(product.getName(), product.getSpec(), quantity, price);
        item.ownProductId = product.getId();
        return item;
    }

    /**
     * 주문 수정(#1101): 이미 주문에 있던 줄은 접수 때 스냅샷(상품명·규격·온우림 상품·수주사·참고 발주가·연결 상품)을 그대로 두고
     * 수량·판매단가만 바꾼다(단가 null 이면 기존 단가). 상품 마스터가 그 사이 바뀌어도 지난 주문 줄은 바뀌지 않는다.
     */
    public static ShopOrderItem keep(ShopOrderItem existing, int quantity, Long unitPrice) {
        long price = unitPrice != null ? unitPrice : existing.unitPrice;
        if (quantity < 1 || quantity > MAX_QUANTITY || price < 0 || price > UNIT_PRICE_MAX) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
        }
        return restore(null, existing.saleSettingId, existing.onurimProductId, existing.vendorCompanyId,
            existing.vendorName, existing.name, existing.spec, quantity, price, existing.onurimPrice, price * quantity,
            existing.ownProductId);
    }

    /**
     * 직원 발주 확정(#1107): 이 줄을 온우림 상품(같은 브랜드 판매 설정)으로 보낸다. 고객 쪽 스냅샷(판매 설정 id·자체 상품 id·
     * 상품명·규격·수량·판매단가)은 그대로 두고 온우림 상품·수주사·발주가만 그 상품의 지금 값으로 바꾼 새 줄.
     */
    public ShopOrderItem dispatchAs(BrandSaleSetting product) {
        return restore(null, saleSettingId, product.getOnurimProductId(), product.getVendorCompanyId(),
            product.getVendorName(), name, spec, quantity, unitPrice, product.getOnurimPrice(), lineAmount, ownProductId);
    }

    /** 판매 설정(온우림 상품)에 연결되지 않은 상품인가 — 직접 입력·자체 상품 */
    public boolean isDirect() {
        return saleSettingId == null;
    }

    @SuppressWarnings("java:S107")
    public static ShopOrderItem restore(Long id, Long saleSettingId, Long onurimProductId, Long vendorCompanyId,
                                        String vendorName, String name, int quantity, long unitPrice,
                                        Long onurimPrice, long lineAmount) {
        return restore(id, saleSettingId, onurimProductId, vendorCompanyId, vendorName, name, null, quantity, unitPrice,
            onurimPrice, lineAmount);
    }

    @SuppressWarnings("java:S107")
    public static ShopOrderItem restore(Long id, Long saleSettingId, Long onurimProductId, Long vendorCompanyId,
                                        String vendorName, String name, String spec, int quantity, long unitPrice,
                                        Long onurimPrice, long lineAmount) {
        return restore(id, saleSettingId, onurimProductId, vendorCompanyId, vendorName, name, spec, quantity, unitPrice,
            onurimPrice, lineAmount, null);
    }

    @SuppressWarnings("java:S107")
    public static ShopOrderItem restore(Long id, Long saleSettingId, Long onurimProductId, Long vendorCompanyId,
                                        String vendorName, String name, String spec, int quantity, long unitPrice,
                                        Long onurimPrice, long lineAmount, Long ownProductId) {
        ShopOrderItem item = new ShopOrderItem();
        item.ownProductId = ownProductId;
        item.id = id;
        item.saleSettingId = saleSettingId;
        item.onurimProductId = onurimProductId;
        item.vendorCompanyId = vendorCompanyId;
        item.vendorName = vendorName;
        item.name = name;
        item.spec = spec;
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
    public Long getOnurimPrice() { return onurimPrice; }
    public String getSpec() { return spec; }
    public long getLineAmount() { return lineAmount; }
    public Long getOwnProductId() { return ownProductId; }
}
