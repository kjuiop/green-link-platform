package com.greenlink.shopcore.application.deposit.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.deposit.dto.InvoiceView;

import java.time.YearMonth;
import java.util.Set;

public interface ShopInvoiceUseCase {

    /** orderIds 가 비어 있으면 그 달 주문 전부, 있으면 그 안에서만 */
    InvoiceView invoice(ManagementActor actor, Long brandId, Long customerId, YearMonth month, Set<Long> orderIds);
}
