package com.greenlink.shopcore.domain.evidence.port;

import com.greenlink.shopcore.domain.evidence.model.EvidenceStatus;
import com.greenlink.shopcore.domain.evidence.model.OrderEvidence;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

public interface OrderEvidenceRepository {

    Optional<OrderEvidence> findByOrderId(Long brandId, Long orderId);

    /** 목록 '증빙' 컬럼용. 행이 없는 주문은 결과에 없다(= 미처리) */
    Map<Long, EvidenceStatus> statusesOf(Long brandId, Collection<Long> orderIds);

    /** 새 행이면 만들고(주문당 하나 — 동시 생성은 유일 제약으로 거절), 있으면 버전 확인 후 저장 */
    OrderEvidence save(OrderEvidence evidence);
}
