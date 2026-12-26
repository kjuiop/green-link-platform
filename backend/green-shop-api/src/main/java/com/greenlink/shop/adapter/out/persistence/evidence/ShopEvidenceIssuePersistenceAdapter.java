package com.greenlink.shop.adapter.out.persistence.evidence;

import com.greenlink.shopcore.domain.evidence.model.EvidenceIssue;
import com.greenlink.shopcore.domain.evidence.port.EvidenceIssueRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
class ShopEvidenceIssuePersistenceAdapter implements EvidenceIssueRepository {

    private final ShopEvidenceIssueJpaRepository jpaRepository;

    ShopEvidenceIssuePersistenceAdapter(ShopEvidenceIssueJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public List<EvidenceIssue> findAllByOrderId(Long brandId, Long orderId) {
        return jpaRepository.findAllByBrandIdAndOrderIdOrderByIdDesc(brandId, orderId).stream()
            .map(ShopEvidenceIssueJpaEntity::toDomain).toList();
    }

    @Override
    public EvidenceIssue save(EvidenceIssue issue) {
        ShopEvidenceIssueJpaEntity e;
        if (issue.getId() == null) {
            e = ShopEvidenceIssueJpaEntity.from(issue);
        } else {
            e = jpaRepository.findById(issue.getId()).orElseThrow();
            e.apply(issue);
        }
        return jpaRepository.save(e).toDomain();
    }
}
