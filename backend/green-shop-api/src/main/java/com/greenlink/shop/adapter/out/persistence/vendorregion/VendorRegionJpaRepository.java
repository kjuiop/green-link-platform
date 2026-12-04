package com.greenlink.shop.adapter.out.persistence.vendorregion;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

interface VendorRegionJpaRepository extends JpaRepository<VendorRegionJpaEntity, Long> {
    List<VendorRegionJpaEntity> findByVendorCompanyIdIn(Collection<Long> vendorCompanyIds);

    @Modifying
    @Query("delete from VendorRegionJpaEntity")
    void deleteAllRows();
}
