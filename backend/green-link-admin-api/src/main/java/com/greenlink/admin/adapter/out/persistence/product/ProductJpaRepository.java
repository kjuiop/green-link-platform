package com.greenlink.admin.adapter.out.persistence.product;

import com.greenlink.core.domain.product.model.ProductCategory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductJpaRepository extends JpaRepository<ProductJpaEntity, Long> {

    @Query("select p from ProductJpaEntity p where p.id = :id and p.companyId = :companyId and p.isDeleted = false")
    Optional<ProductJpaEntity> findByIdAndCompanyId(@Param("id") Long id, @Param("companyId") Long companyId);

    // 삭제된 복사본도 포함한다: 기본상품 수정이 삭제된 복사본에도 반영되어야 복구 시 값이 어긋나지 않는다.
    List<ProductJpaEntity> findAllByBaseProductId(Long baseProductId);

    @Query("select p from ProductJpaEntity p where p.companyId = :companyId and p.enabled = true and p.isDeleted = false "
            + "order by p.sortOrder asc, p.id asc")
    List<ProductJpaEntity> findAllEnabledByCompanyId(@Param("companyId") Long companyId);

    @Query("select p from ProductJpaEntity p where p.companyId = :companyId "
            + "and (:keyword is null or p.name like concat('%', :keyword, '%')) "
            + "and (:category is null or p.category = :category) "
            + "and (:noneOnly = false or p.category is null) "
            + "and p.isDeleted = false "
            + "and (:enabledOnly = false or p.enabled = true)")
    Page<ProductJpaEntity> search(@Param("companyId") Long companyId,
                                  @Param("keyword") String keyword,
                                  @Param("category") ProductCategory category,
                                  @Param("noneOnly") boolean noneOnly,
                                  @Param("enabledOnly") boolean enabledOnly,
                                  Pageable pageable);

    @Query("select p from ProductJpaEntity p where p.companyId is not null and p.id > :afterId order by p.id asc")
    List<ProductJpaEntity> findOwnedIncludingDeletedAfterId(@Param("afterId") long afterId, Pageable pageable);

    @Query("select p.baseProductId from ProductJpaEntity p "
            + "where p.companyId = :companyId and p.baseProductId is not null and p.isDeleted = false")
    List<Long> findBaseProductIdsByCompanyId(@Param("companyId") Long companyId);

    @Query("select p from ProductJpaEntity p "
            + "where p.companyId = :companyId and p.baseProductId is not null and p.isDeleted = true")
    List<ProductJpaEntity> findDeletedBaseCopiesByCompanyId(@Param("companyId") Long companyId);
}
