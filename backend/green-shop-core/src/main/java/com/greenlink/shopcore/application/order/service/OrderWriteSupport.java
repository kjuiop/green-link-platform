package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.order.dto.ReceiveOrderCommand;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProduct;
import com.greenlink.shopcore.domain.ownproduct.port.OwnProductRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 직원 접수·수정(#1093)이 같이 쓰는 상품 줄 만들기·고른 고객 갱신. 번호로 고객을 찾아 붙이지 않는다(#1144). 빈이 아니라 각 writer 가 들고 있다 —
 * 호출한 writer 의 트랜잭션 안에서 돈다(여기에는 트랜잭션을 두지 않는다).
 */
final class OrderWriteSupport {

    private final BrandSaleSettingRepository saleSettingRepository;
    private final ShopCustomerRepository customerRepository;
    private final OwnProductRepository ownProductRepository;

    OrderWriteSupport(BrandSaleSettingRepository saleSettingRepository, ShopCustomerRepository customerRepository,
                      OwnProductRepository ownProductRepository) {
        this.saleSettingRepository = saleSettingRepository;
        this.ownProductRepository = ownProductRepository;
        this.customerRepository = customerRepository;
    }

    /**
     * 상품 줄 만들기. existing 은 수정 전 주문 줄(새 접수는 빈 목록).
     * 자체 상품(#1099)은 같은 브랜드 상품만, 사용 중지 상품은 이미 주문에 있던 상품일 때만 받는다 — 중지 때문에 기존 주문 수정이 막히지 않게.
     * 이미 주문에 있던 자체 상품·판매 설정 줄은 접수 때 스냅샷을 그대로 두고 수량·단가만 바꾼다(#1101).
     */
    List<ShopOrderItem> buildItems(Long brandId, List<ReceiveOrderCommand.Line> lines, List<ShopOrderItem> existing) {
        if (lines == null || lines.isEmpty() || lines.size() > ShopOrder.MAX_ITEMS
            || lines.stream().anyMatch(java.util.Objects::isNull)
            || lines.stream().anyMatch(l -> !l.isDirect() && l.isOwn())) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
        }
        List<Long> settingIds = lines.stream().filter(l -> !l.isDirect()).map(ReceiveOrderCommand.Line::saleSettingId)
            .distinct().toList();
        // 같은 브랜드 판매 설정만. 노출 여부는 보지 않는다(직원은 숨긴 상품도 접수)
        Map<Long, BrandSaleSetting> settings = settingIds.isEmpty() ? Map.of()
            : saleSettingRepository.findAllByIdInAndBrandId(settingIds, brandId).stream()
                .collect(Collectors.toMap(BrandSaleSetting::getId, Function.identity()));
        List<Long> ownIds = lines.stream().filter(ReceiveOrderCommand.Line::isOwn)
            .map(ReceiveOrderCommand.Line::ownProductId).distinct().toList();
        Map<Long, OwnProduct> owns = ownIds.isEmpty() ? Map.of()
            : ownProductRepository.findAllByIdInAndBrandId(ownIds, brandId).stream()
                .collect(Collectors.toMap(OwnProduct::getId, Function.identity()));
        // 한 주문 안에서 판매 설정·자체 상품은 중복이 없어 id 로 기존 줄을 찾는다
        Map<Long, ShopOrderItem> keptOwn = existing.stream().filter(i -> i.getOwnProductId() != null)
            .collect(Collectors.toMap(ShopOrderItem::getOwnProductId, Function.identity(), (a, b) -> a));
        Map<Long, ShopOrderItem> keptSetting = existing.stream().filter(i -> !i.isDirect())
            .collect(Collectors.toMap(ShopOrderItem::getSaleSettingId, Function.identity(), (a, b) -> a));
        List<ShopOrderItem> items = new ArrayList<>();
        for (ReceiveOrderCommand.Line line : lines) {
            if (line.isOwn()) {
                items.add(ownItem(owns.get(line.ownProductId()), line, keptOwn.get(line.ownProductId())));
                continue;
            }
            if (line.isDirect()) {
                if (line.unitPrice() == null) {
                    throw new ShopBusinessException(ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
                }
                items.add(ShopOrderItem.direct(line.name(), line.spec(), line.quantity(), line.unitPrice()));
                continue;
            }
            BrandSaleSetting setting = settings.get(line.saleSettingId());
            if (setting == null) {
                throw new ShopBusinessException(ShopErrorCode.SALE_SETTING_NOT_FOUND);
            }
            ShopOrderItem kept = keptSetting.get(setting.getId());
            items.add(kept != null ? ShopOrderItem.keep(kept, line.quantity(), line.unitPrice())
                : ShopOrderItem.of(setting, line.quantity(), line.unitPrice()));
        }
        return items;
    }

    private static ShopOrderItem ownItem(OwnProduct product, ReceiveOrderCommand.Line line, ShopOrderItem kept) {
        if (product == null) {
            throw new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_NOT_FOUND);
        }
        if (kept != null) {
            return ShopOrderItem.keep(kept, line.quantity(), line.unitPrice());
        }
        if (!product.isActive()) {
            throw new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_INACTIVE);
        }
        return ShopOrderItem.own(product, line.quantity(), line.unitPrice());
    }

    /** 고른 고객: 최근 주문 시각만 갱신(이름은 고객 관리에서) */
    Long touch(ShopCustomer customer, LocalDateTime now) {
        customer.recordOrder(null, now);
        return customerRepository.save(customer).getId();
    }

}
