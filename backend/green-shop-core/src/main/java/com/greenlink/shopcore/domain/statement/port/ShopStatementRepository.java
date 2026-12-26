package com.greenlink.shopcore.domain.statement.port;

import com.greenlink.shopcore.domain.statement.model.ShopStatement;
import com.greenlink.shopcore.domain.statement.model.StatementLine;

import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ShopStatementRepository {

    ShopStatement save(ShopStatement statement);

    Optional<ShopStatement> findById(Long brandId, Long statementId);

    /** 최근 것부터(취소 포함) */
    List<ShopStatement> findAllByCustomerAndMonth(Long brandId, Long customerId, YearMonth month);

    /** 번호 매기기용 — 그 달 브랜드 명세표 수(취소 포함) */
    long countByMonth(Long brandId, YearMonth month);

    /** 새 줄은 만들고(같은 주문이 이미 유효한 줄에 있으면 유일 제약으로 거절), 있는 줄은 고친다 */
    List<StatementLine> saveLines(List<StatementLine> lines);

    List<StatementLine> findLines(Collection<Long> statementIds);

    /** 유효한(취소되지 않은) 명세표에 든 주문 줄 */
    List<StatementLine> findActiveLinesByOrderIds(Long brandId, Collection<Long> orderIds);
}
