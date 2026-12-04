package com.greenlink.shop.adapter.out.persistence.vendorregion;

import com.greenlink.shopcore.domain.vendorregion.model.VendorRegion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/** 꽃집 배송 지역(온우림 동기화가 통째로 채운다). sido 는 약칭, sigungu "전체" 는 시도 전부. */
@Entity
@Table(name = "shop_vendor_regions",
    indexes = @Index(name = "idx_shop_vendor_regions_vendor", columnList = "vendor_company_id"))
public class VendorRegionJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "vendor_company_id", nullable = false)
    private Long vendorCompanyId;

    @Column(nullable = false, length = 20)
    private String sido;

    @Column(nullable = false, length = 30)
    private String sigungu;

    protected VendorRegionJpaEntity() {}

    static VendorRegionJpaEntity from(VendorRegion region) {
        VendorRegionJpaEntity e = new VendorRegionJpaEntity();
        e.vendorCompanyId = region.vendorCompanyId();
        e.sido = region.sido();
        e.sigungu = region.sigungu();
        return e;
    }

    VendorRegion toDomain() {
        return new VendorRegion(vendorCompanyId, sido, sigungu);
    }
}
