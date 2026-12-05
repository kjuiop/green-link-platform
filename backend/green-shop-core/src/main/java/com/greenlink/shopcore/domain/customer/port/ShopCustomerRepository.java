package com.greenlink.shopcore.domain.customer.port;

import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerPage;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerType;

import java.util.Optional;

public interface ShopCustomerRepository {
    /**
     * 새 고객이면 만든다((brand_id, phone) 유니크 충돌 시 DataIntegrityViolationException).
     * 있는 고객이면 주문 정보(이름·최근 주문 시각)만 반영한다 — 메모는 {@link #saveMemo} 로만 바뀐다.
     */
    ShopCustomer save(ShopCustomer customer);
    /** 메모·수정자·수정 시각만 반영한다(주문 정보와 서로 덮어쓰지 않게). */
    ShopCustomer saveMemo(ShopCustomer customer);
    Optional<ShopCustomer> findByBrandIdAndPhone(Long brandId, String phone);
    Optional<ShopCustomer> findByIdAndBrandId(Long id, Long brandId);
    /** 브랜드 안에서 최근 주문순. keyword 는 이름 또는 휴대폰 숫자 부분 일치, type 은 없으면 전체. */
    ShopCustomerPage search(Long brandId, String keyword, ShopCustomerType type, int page, int size);
}
