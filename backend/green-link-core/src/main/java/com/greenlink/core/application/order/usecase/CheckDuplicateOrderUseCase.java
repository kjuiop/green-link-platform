package com.greenlink.core.application.order.usecase;

import com.greenlink.core.application.order.dto.DuplicateCheckCommand;
import com.greenlink.core.application.order.dto.DuplicateOrderCandidate;

import java.util.List;

public interface CheckDuplicateOrderUseCase {

    /** 같은 발주사의 비슷한 주문(최대 5건, 일치 많은 순). */
    List<DuplicateOrderCandidate> check(DuplicateCheckCommand cmd);

    /** 경고를 보고도 등록한 경우 이력에 남긴다. */
    void recordIgnoredWarning(Long orderId, List<String> similarOrderNumbers);
}
