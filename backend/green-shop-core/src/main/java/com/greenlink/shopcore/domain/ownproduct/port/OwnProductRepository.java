package com.greenlink.shopcore.domain.ownproduct.port;

import com.greenlink.shopcore.domain.ownproduct.model.OwnProduct;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductFilter;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductPage;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OwnProductRepository {
    /** 등록·수정. 바로 반영해 (brand_id, code) 유니크 충돌이면 DataIntegrityViolationException */
    OwnProduct save(OwnProduct product);
    Optional<OwnProduct> findByIdAndBrandId(Long id, Long brandId);
    /** 같은 브랜드 상품만(사용 여부는 보지 않는다) */
    List<OwnProduct> findAllByIdInAndBrandId(Collection<Long> ids, Long brandId);
    boolean existsByBrandIdAndCode(Long brandId, String code);
    /** 사용 중 먼저, 그다음 상품명순 */
    OwnProductPage search(Long brandId, OwnProductFilter filter, int page, int size);
}
