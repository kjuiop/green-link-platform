package com.greenlink.shopcore.domain.order.port;

import com.greenlink.shopcore.domain.order.model.ShopOrder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ShopOrderRepository {
    ShopOrder save(ShopOrder order);
    Optional<ShopOrder> findByBrandIdAndOrderNo(Long brandId, String orderNo);
    boolean existsByBrandIdAndOrderNo(Long brandId, String orderNo);
    /** 결제대기이면서 만료 시각이 지난 주문. 한 번에 최대 500건. */
    List<ShopOrder> findPendingExpired(LocalDateTime now);
}
