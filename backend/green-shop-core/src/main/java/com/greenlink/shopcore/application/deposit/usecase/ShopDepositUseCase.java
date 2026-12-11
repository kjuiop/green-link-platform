package com.greenlink.shopcore.application.deposit.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.deposit.dto.AllocationLine;
import com.greenlink.shopcore.application.deposit.dto.CustomerStatementView;
import com.greenlink.shopcore.application.deposit.dto.DepositCommand;
import com.greenlink.shopcore.application.deposit.dto.DepositListView;
import com.greenlink.shopcore.application.deposit.dto.DepositView;
import com.greenlink.shopcore.application.deposit.dto.OrderDepositView;
import com.greenlink.shopcore.application.deposit.dto.ReceivableListView;

import java.time.YearMonth;
import java.util.List;

/** 입금·배분·미수(#1113) */
public interface ShopDepositUseCase {

    DepositView register(ManagementActor actor, Long brandId, DepositCommand command);

    DepositView allocate(ManagementActor actor, Long brandId, Long depositId, List<AllocationLine> lines);

    DepositView release(ManagementActor actor, Long brandId, Long depositId, Long allocationId);

    DepositView cancel(ManagementActor actor, Long brandId, Long depositId, String reason);

    DepositListView monthly(ManagementActor actor, Long brandId, YearMonth month, int page, int size);

    DepositView get(ManagementActor actor, Long brandId, Long depositId);

    ReceivableListView receivables(ManagementActor actor, Long brandId, Long customerId, int page, int size);

    OrderDepositView order(ManagementActor actor, Long brandId, Long orderId);

    CustomerStatementView customerStatement(ManagementActor actor, Long brandId, Long customerId);
}
