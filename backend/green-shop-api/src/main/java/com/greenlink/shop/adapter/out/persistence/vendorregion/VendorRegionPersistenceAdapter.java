package com.greenlink.shop.adapter.out.persistence.vendorregion;

import com.greenlink.shopcore.domain.vendorregion.model.VendorRegion;
import com.greenlink.shopcore.domain.vendorregion.port.VendorRegionRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
class VendorRegionPersistenceAdapter implements VendorRegionRepository {

    private final VendorRegionJpaRepository jpaRepository;

    VendorRegionPersistenceAdapter(VendorRegionJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    /**
     * 꽃집·지역 수가 작아(수백 줄) 바뀌었으면 전부 지우고 다시 넣는다. 한 트랜잭션이라 읽는 쪽은 이전 또는 새 목록만 본다.
     * 동기화가 10분마다 돌므로 그대로면 쓰지 않는다.
     */
    @Override
    @Transactional
    public void replaceAll(List<VendorRegion> regions) {
        Set<VendorRegion> current = jpaRepository.findAll().stream()
            .map(VendorRegionJpaEntity::toDomain).collect(Collectors.toSet());
        if (current.equals(new HashSet<>(regions))) {
            return;
        }
        jpaRepository.deleteAllRows();
        jpaRepository.saveAll(regions.stream().map(VendorRegionJpaEntity::from).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<VendorRegion> findByVendorCompanyIdIn(Collection<Long> vendorCompanyIds) {
        if (vendorCompanyIds.isEmpty()) {
            return List.of();
        }
        return jpaRepository.findByVendorCompanyIdIn(vendorCompanyIds).stream()
            .map(VendorRegionJpaEntity::toDomain).toList();
    }
}
