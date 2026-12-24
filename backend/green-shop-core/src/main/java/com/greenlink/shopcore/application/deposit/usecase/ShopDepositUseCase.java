package com.greenlink.shopcore.application.deposit.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.deposit.dto.AllocationLine;
import com.greenlink.shopcore.application.deposit.dto.CustomerStatementView;
import com.greenlink.shopcore.application.deposit.dto.DepositCommand;
import com.greenlink.shopcore.application.deposit.dto.DepositListView;
import com.greenlink.shopcore.application.deposit.dto.DepositView;
import com.greenlink.shopcore.application.deposit.dto.OrderDepositView;
import com.greenlink.shopcore.application.deposit.dto.PrepaidListView;
import com.greenlink.shopcore.application.deposit.dto.RefundCommand;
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

    DepositView refund(ManagementActor actor, Long brandId, Long depositId, RefundCommand command);

    DepositView cancelRefund(ManagementActor actor, Long brandId, Long depositId, Long refundId, String reason);

    DepositView assignCustomer(ManagementActor actor, Long brandId, Long depositId, Long customerId);

    /**
     * 주문 고객의 선수금으로 미수를 채우고 쓴 금액을 돌려준다. amount 가 없으면 min(미수, 선수금).
     * 바뀐 주문 입금 상태는 {@link #order} 로 다시 읽는다(같은 클래스 안 호출로 읽기 트랜잭션이 빠지지 않게).
     */
    long usePrepaid(ManagementActor actor, Long brandId, Long orderId, Long amount);

    PrepaidListView prepaid(ManagementActor actor, Long brandId, int page, int size);
}
