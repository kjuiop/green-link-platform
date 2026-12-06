package com.greenlink.core.domain.shopservice.port;

import com.greenlink.core.domain.shopservice.model.ShopOrderLink;

import java.util.Optional;

public interface ShopOrderLinkRepository {
    Optional<ShopOrderLink> findByExternalRef(String externalRef);

    /** unique 제약 위반을 즉시 드러내기 위해 flush까지 수행한다. */
    ShopOrderLink saveAndFlush(ShopOrderLink link);
}
