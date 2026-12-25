package com.greenlink.shop.adapter.out.persistence.customer;

import com.greenlink.shopcore.domain.customer.model.CustomerContact;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerContactRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
@Transactional
class ShopCustomerContactPersistenceAdapter implements ShopCustomerContactRepository {

    private final ShopCustomerContactJpaRepository jpaRepository;

    ShopCustomerContactPersistenceAdapter(ShopCustomerContactJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerContact> findByCustomer(Long brandId, Long customerId) {
        return jpaRepository.findByBrandIdAndCustomerIdOrderByIdAsc(brandId, customerId).stream()
            .map(ShopCustomerContactJpaEntity::toDomain).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CustomerContact> findById(Long brandId, Long customerId, Long contactId) {
        return jpaRepository.findByIdAndBrandIdAndCustomerId(contactId, brandId, customerId)
            .map(ShopCustomerContactJpaEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public long countByCustomer(Long brandId, Long customerId) {
        return jpaRepository.countByBrandIdAndCustomerId(brandId, customerId);
    }

    @Override
    public CustomerContact save(CustomerContact contact) {
        if (contact.getId() == null) {
            return jpaRepository.save(ShopCustomerContactJpaEntity.from(contact)).toDomain();
        }
        ShopCustomerContactJpaEntity e = jpaRepository
            .findByIdAndBrandIdAndCustomerId(contact.getId(), contact.getBrandId(), contact.getCustomerId())
            .orElseThrow(() -> new IllegalStateException("contact not found: " + contact.getId()));
        e.apply(contact);
        return e.toDomain();
    }

    @Override
    public int moveToCustomer(Long brandId, Long fromCustomerId, Long toCustomerId) {
        return jpaRepository.moveToCustomer(brandId, fromCustomerId, toCustomerId);
    }

    @Override
    public void delete(CustomerContact contact) {
        jpaRepository.findByIdAndBrandIdAndCustomerId(contact.getId(), contact.getBrandId(), contact.getCustomerId())
            .ifPresent(jpaRepository::delete);
    }
}
