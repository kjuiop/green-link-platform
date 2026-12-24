package com.greenlink.shopcore.application.print.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder;
import com.greenlink.shopcore.application.print.dto.PrintRequestCommand;
import com.greenlink.shopcore.application.print.dto.PrintRequested;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.print.model.PrintLog;
import com.greenlink.shopcore.domain.print.port.PrintLogRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** 출력 기록 저장(#1125). 원본 반영(주문 저장·감사 로그)과 출력 기록이 한 트랜잭션. 서비스와 다른 빈 — 자기 호출 금지(#1053). */
@Component
public class ShopPrintWriter {

    private static final int RIBBON_MAX = 100;
    private static final int CARD_MAX = 500;

    private final ShopOrderRepository orderRepository;
    private final PrintLogRepository printRepository;
    private final AuditRecorder audit;
    private final ShopLedgerRecorder ledger;

    public ShopPrintWriter(ShopOrderRepository orderRepository, PrintLogRepository printRepository, AuditRecorder audit,
                           ShopLedgerRecorder ledger) {
        this.orderRepository = orderRepository;
        this.printRepository = printRepository;
        this.audit = audit;
        this.ledger = ledger;
    }

    @Transactional
    public PrintRequested request(Long brandId, Long orderId, PrintRequestCommand command, Long adminId,
                                  String adminName, LocalDateTime now) {
        if (command == null || command.docType() == null) {
            throw new ShopBusinessException(ShopErrorCode.PRINT_INVALID);
        }
        ShopOrder order = orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        String reason = PrintLog.normalizeReason(command.reprintReason());
        if (reason == null && printRepository.existsPrinted(brandId, orderId, command.docType())) {
            throw new ShopBusinessException(ShopErrorCode.PRINT_REPRINT_REASON_REQUIRED);
        }
        if (!command.docType().editsTexts()) {
            // 거래명세표·간이영수증은 문구가 없다 — 원본 반영 요청은 잘못된 요청, 문구는 기록하지 않는다(#1129)
            if (command.applyToOrder()) {
                throw new ShopBusinessException(ShopErrorCode.PRINT_INVALID);
            }
            if (order.getOrderStatus() == ShopCustomerOrderStatus.CANCELLED) {
                throw new ShopBusinessException(ShopErrorCode.DOCUMENT_ORDER_CANCELLED); // 문서 내용 API 와 같은 규칙
            }
            PrintLog saved = printRepository.save(PrintLog.request(brandId, orderId, command.docType(), adminId,
                adminName, now, reason, true, null, null, null, false)); // 금액이 본문인 문서
            return new PrintRequested(saved, order.getVersion());
        }
        String left = text(command.ribbonLeft(), order.getDetails().ribbonLeft(), RIBBON_MAX);
        String right = text(command.ribbonRight(), order.getDetails().ribbonRight(), RIBBON_MAX);
        String card = text(command.cardMessage(), order.getIntake().cardMessage(), CARD_MAX);

        boolean applied = false;
        if (command.applyToOrder()) {
            if (command.expectedVersion() == null || !command.expectedVersion().equals(order.getVersion())) {
                throw new ShopBusinessException(ShopErrorCode.ORDER_REVISE_CONFLICT);
            }
            List<String> changes = order.changePrintTexts(left, right, card);
            if (!changes.isEmpty()) {
                order = orderRepository.save(order);
                ledger.sync(order); // 문구만 바뀌어 금액 차이는 없지만 주문 저장마다 장부를 맞춘다(LedgerSyncCoverageTest)
                audit.record(AuditEntry.of(AuditAction.ORDER_UPDATE, null, brandId, "ORDER", order.getId(),
                    order.getOrderNo() + " 출력 중 문구 수정: " + String.join(", ", changes)));
                applied = true;
            }
        }
        PrintLog saved = printRepository.save(PrintLog.request(brandId, orderId, command.docType(), adminId, adminName,
            now, reason, command.showAmount(), left, right, card, applied));
        return new PrintRequested(saved, order.getVersion());
    }

    @Transactional
    public PrintLog resolve(Long brandId, Long orderId, Long printId, boolean printed, Long adminId, boolean superAdmin,
                            LocalDateTime now) {
        PrintLog log = printRepository.findByIdAndBrandId(printId, brandId)
            .filter(p -> p.getOrderId().equals(orderId))
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.PRINT_NOT_FOUND));
        log.resolve(printed, adminId, superAdmin, now);
        return printRepository.save(log);
    }

    /** 보낸 값이 없으면(null) 주문 값. 보낸 값은 공백 정리, 길이 초과는 PRINT_INVALID, 빈 문자열은 '문구 없음' */
    private static String text(String sent, String original, int max) {
        if (sent == null) {
            return original;
        }
        String v = sent.trim();
        if (v.length() > max) {
            throw new ShopBusinessException(ShopErrorCode.PRINT_INVALID);
        }
        return v.isEmpty() ? null : v;
    }
}
