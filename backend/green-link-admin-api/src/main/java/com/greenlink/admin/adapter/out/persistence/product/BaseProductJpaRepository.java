package com.greenlink.admin.adapter.out.persistence.product;

import com.greenlink.core.domain.product.model.ProductCategory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BaseProductJpaRepository extends JpaRepository<BaseProductJpaEntity, Long> {

    @Query("select b from BaseProductJpaEntity b where b.id = :id and b.isDeleted = false")
    Optional<BaseProductJpaEntity> findActiveById(@Param("id") Long id);

    @Query(value = "select b from BaseProductJpaEntity b where b.isDeleted = false "
            + "and (:category is null or b.category = :category) and (:noneOnly = false or b.category is null)",
            countQuery = "select count(b) from BaseProductJpaEntity b where b.isDeleted = false "
            + "and (:category is null or b.category = :category) and (:noneOnly = false or b.category is null)")
    Page<BaseProductJpaEntity> findAllActive(@Param("category") ProductCategory category,
                                             @Param("noneOnly") boolean noneOnly,
                                             Pageable pageable);

    @Query("select b from BaseProductJpaEntity b where b.isDeleted = false")
    List<BaseProductJpaEntity> findAllActive(Sort sort);

    @Query("select b from BaseProductJpaEntity b where b.id in :ids and b.isDeleted = false")
    List<BaseProductJpaEntity> findAllActiveByIdIn(@Param("ids") Collection<Long> ids);
}
