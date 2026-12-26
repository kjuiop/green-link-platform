package com.greenlink.shop.adapter.out.persistence.statement;

import com.greenlink.shopcore.domain.statement.model.ShopStatement;
import com.greenlink.shopcore.domain.statement.model.StatementLine;
import com.greenlink.shopcore.domain.statement.port.ShopStatementRepository;
import org.springframework.stereotype.Repository;

import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
class ShopStatementPersistenceAdapter implements ShopStatementRepository {

    private final ShopStatementJpaRepository statementJpa;
    private final ShopStatementLineJpaRepository lineJpa;

    ShopStatementPersistenceAdapter(ShopStatementJpaRepository statementJpa, ShopStatementLineJpaRepository lineJpa) {
        this.statementJpa = statementJpa;
        this.lineJpa = lineJpa;
    }

    @Override
    public ShopStatement save(ShopStatement statement) {
        ShopStatementJpaEntity e;
        if (statement.getId() == null) {
            e = ShopStatementJpaEntity.from(statement);
        } else {
            e = statementJpa.findById(statement.getId()).orElseThrow();
            e.apply(statement);
        }
        // 번호 겹침(유일 제약)을 이 자리에서 드러내 서비스가 '다시 해 주세요'로 바꾸게
        return statementJpa.saveAndFlush(e).toDomain();
    }

    @Override
    public Optional<ShopStatement> findById(Long brandId, Long statementId) {
        return statementJpa.findByIdAndBrandId(statementId, brandId).map(ShopStatementJpaEntity::toDomain);
    }

    @Override
    public List<ShopStatement> findAllByCustomerAndMonth(Long brandId, Long customerId, YearMonth month) {
        return statementJpa.findAllByBrandIdAndCustomerIdAndMonthOrderByIdDesc(brandId, customerId, month.toString())
            .stream().map(ShopStatementJpaEntity::toDomain).toList();
    }

    @Override
    public long countByMonth(Long brandId, YearMonth month) {
        return statementJpa.countByBrandIdAndMonth(brandId, month.toString());
    }

    @Override
    public List<StatementLine> saveLines(List<StatementLine> lines) {
        if (lines.isEmpty()) {
            return List.of();
        }
        List<ShopStatementLineJpaEntity> entities = lines.stream().map(l -> {
            if (l.getId() == null) {
                return ShopStatementLineJpaEntity.from(l);
            }
            ShopStatementLineJpaEntity e = lineJpa.findById(l.getId()).orElseThrow();
            e.apply(l);
            return e;
        }).toList();
        // 중복 포함(유일 제약)을 이 자리에서 드러낸다
        List<ShopStatementLineJpaEntity> saved = lineJpa.saveAllAndFlush(entities);
        return saved.stream().map(ShopStatementLineJpaEntity::toDomain).toList();
    }

    @Override
    public List<StatementLine> findLines(Collection<Long> statementIds) {
        if (statementIds == null || statementIds.isEmpty()) {
            return List.of();
        }
        return lineJpa.findAllByStatementIdInOrderByIdAsc(statementIds).stream()
            .map(ShopStatementLineJpaEntity::toDomain).toList();
    }

    @Override
    public List<StatementLine> findActiveLinesByOrderIds(Long brandId, Collection<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return List.of();
        }
        return lineJpa.findAllByBrandIdAndActiveOrderIdIn(brandId, orderIds).stream()
            .map(ShopStatementLineJpaEntity::toDomain).toList();
    }
}
