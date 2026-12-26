package com.greenlink.shopcore.application.statement.service;

import com.greenlink.shopcore.application.evidence.service.ShopOrderEvidenceWriter;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.statement.model.ShopStatement;
import com.greenlink.shopcore.domain.statement.model.StatementLine;
import com.greenlink.shopcore.domain.statement.port.ShopStatementRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 명세표·포함 주문·주문 증빙(상태·발행 기록·감사 로그)을 한 트랜잭션으로(#1201).
 * 서비스와 다른 빈, 증빙 기록은 {@link ShopOrderEvidenceWriter}(또 다른 빈)에 합류 — 자기 호출 금지(#1053).
 */
@Component
public class ShopStatementWriter {

    private static final DateTimeFormatter NO_MONTH = DateTimeFormatter.ofPattern("yyyyMM");

    private final ShopStatementRepository statementRepository;
    private final ShopOrderEvidenceWriter evidenceWriter;

    public ShopStatementWriter(ShopStatementRepository statementRepository, ShopOrderEvidenceWriter evidenceWriter) {
        this.statementRepository = statementRepository;
        this.evidenceWriter = evidenceWriter;
    }

    /** orders: 발행할 주문(순서대로), sales: 주문별 발행 당시 매출 */
    @Transactional
    public ShopStatement issue(Long brandId, Long customerId, YearMonth month, List<ShopOrder> orders,
                               Map<Long, Long> sales, String externalNo, String memo, Long adminId, String adminName,
                               LocalDateTime now) {
        // 같은 달 번호가 겹치면 유일 제약으로 거절 → 서비스가 '다시 해 주세요'
        String no = "ST-" + month.format(NO_MONTH) + "-" + String.format("%04d", statementRepository.countByMonth(brandId, month) + 1);
        long total = orders.stream().mapToLong(o -> sales.get(o.getId())).sum();
        ShopStatement saved = statementRepository.save(ShopStatement.issue(brandId, customerId, month, no, orders.size(),
            total, externalNo, memo, adminId, adminName, now));
        statementRepository.saveLines(orders.stream()
            .map(o -> StatementLine.of(brandId, saved.getId(), o.getId(), o.getOrderNo(), sales.get(o.getId())))
            .toList());
        for (ShopOrder o : orders) {
            evidenceWriter.issueByStatement(brandId, o, no, adminId, adminName, now);
        }
        return saved;
    }

    /** 명세표 취소 — 포함 주문을 풀고(다시 넣을 수 있게) 그 명세표 발행 기록을 되돌림 표시 */
    @Transactional
    public void voidStatement(Long brandId, Long statementId, Map<Long, ShopOrder> orders, String reason, Long adminId,
                              String adminName, LocalDateTime now) {
        ShopStatement statement = statementRepository.findById(brandId, statementId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.STATEMENT_NOT_FOUND));
        statement.voidIt(adminName, now, reason);
        statementRepository.save(statement);
        List<StatementLine> lines = statementRepository.findLines(List.of(statementId)).stream()
            .filter(StatementLine::isActive).toList();
        lines.forEach(StatementLine::release);
        statementRepository.saveLines(lines);
        for (StatementLine line : lines) {
            ShopOrder order = orders.get(line.getOrderId());
            if (order != null) {
                evidenceWriter.revokeStatement(brandId, order, statement.getStatementNo(), statement.getVoidReason(),
                    adminId, adminName, now);
            }
        }
    }

    @Transactional
    public void markDelivered(Long brandId, Long statementId, boolean delivered, String adminName, LocalDateTime now) {
        ShopStatement statement = statementRepository.findById(brandId, statementId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.STATEMENT_NOT_FOUND));
        statement.markDelivered(delivered, adminName, now);
        statementRepository.save(statement);
    }
}
