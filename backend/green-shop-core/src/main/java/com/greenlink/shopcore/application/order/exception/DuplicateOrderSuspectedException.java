package com.greenlink.shopcore.application.order.exception;

import com.greenlink.shopcore.application.order.dto.DuplicateCandidate;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.util.List;

/** 비슷한 주문이 있어 저장하지 않았다(#1083). 직원이 확인하고 duplicateAcknowledged 로 다시 보내면 저장된다 */
public class DuplicateOrderSuspectedException extends ShopBusinessException {

    private final transient List<DuplicateCandidate> candidates;

    public DuplicateOrderSuspectedException(List<DuplicateCandidate> candidates) {
        super(ShopErrorCode.ORDER_INTAKE_DUPLICATE_SUSPECTED);
        this.candidates = List.copyOf(candidates);
    }

    public List<DuplicateCandidate> getCandidates() {
        return candidates;
    }
}
