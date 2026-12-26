package com.greenlink.shopcore.application.statement.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.statement.dto.StatementListView;

import java.time.YearMonth;
import java.util.List;

/** 월말 거래명세표 묶음 발행(#1201). 처리 후에는 그 고객·월의 목록을 돌려준다 */
public interface ShopStatementUseCase {

    StatementListView list(ManagementActor actor, Long brandId, Long customerId, YearMonth month);

    StatementListView issue(ManagementActor actor, Long brandId, Long customerId, YearMonth month, List<Long> orderIds,
                            String externalNo, String memo);

    StatementListView voidStatement(ManagementActor actor, Long brandId, Long statementId, String reason);

    StatementListView markDelivered(ManagementActor actor, Long brandId, Long statementId, boolean delivered);
}
