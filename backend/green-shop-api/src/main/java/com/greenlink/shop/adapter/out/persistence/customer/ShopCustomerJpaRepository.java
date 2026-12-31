package com.greenlink.shop.adapter.out.persistence.customer;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

interface ShopCustomerJpaRepository extends JpaRepository<ShopCustomerJpaEntity, Long>,
    JpaSpecificationExecutor<ShopCustomerJpaEntity> {
    Optional<ShopCustomerJpaEntity> findByBrandIdAndPhone(Long brandId, String phone);
    Optional<ShopCustomerJpaEntity> findByIdAndBrandId(Long id, Long brandId);

    java.util.List<ShopCustomerJpaEntity> findAllByBrandIdAndIdIn(Long brandId, java.util.Collection<Long> ids);
    Optional<ShopCustomerJpaEntity> findByBrandIdAndLoginId(Long brandId, String loginId);
    boolean existsByBrandIdAndLoginId(Long brandId, String loginId);
    Optional<ShopCustomerJpaEntity> findByBrandIdAndKakaoId(Long brandId, String kakaoId);
    List<ShopCustomerJpaEntity> findAllByBrandIdAndPhoneIn(Long brandId, java.util.Collection<String> phones);
    List<ShopCustomerJpaEntity> findByBrandIdAndBizNo(Long brandId, String bizNo, Pageable pageable);
}
