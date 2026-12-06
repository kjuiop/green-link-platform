package com.greenlink.shopcore.application.salesetting.port;

import com.greenlink.shopcore.application.salesetting.dto.CatalogSnapshot;

public interface OnurimCatalogGateway {

    /** 온우림의 수주사·상품 전체를 끝까지 읽어온다. 일부라도 실패하면 예외(SALE_SETTING_CATALOG_UNAVAILABLE). */
    CatalogSnapshot fetchSnapshot();
}
