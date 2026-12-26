package com.greenlink.shopcore.domain.evidence.port;

import com.greenlink.shopcore.domain.evidence.model.EvidenceIssue;

import java.util.List;

public interface EvidenceIssueRepository {

    /** 최근 것부터 */
    List<EvidenceIssue> findAllByOrderId(Long brandId, Long orderId);

    EvidenceIssue save(EvidenceIssue issue);
}
