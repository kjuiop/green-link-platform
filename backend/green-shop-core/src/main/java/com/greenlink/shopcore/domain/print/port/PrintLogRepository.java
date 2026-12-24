package com.greenlink.shopcore.domain.print.port;

import com.greenlink.shopcore.domain.print.model.PrintDocType;
import com.greenlink.shopcore.domain.print.model.PrintLog;

import java.util.List;
import java.util.Optional;

public interface PrintLogRepository {

    PrintLog save(PrintLog log);

    Optional<PrintLog> findByIdAndBrandId(Long id, Long brandId);

    /** 주문의 출력 기록, 최신 먼저 */
    List<PrintLog> findAllByBrandIdAndOrderId(Long brandId, Long orderId);

    /** 같은 주문·문서를 인쇄 확인(PRINTED)한 적이 있나 — 재출력 사유 판단 */
    boolean existsPrinted(Long brandId, Long orderId, PrintDocType docType);
}
