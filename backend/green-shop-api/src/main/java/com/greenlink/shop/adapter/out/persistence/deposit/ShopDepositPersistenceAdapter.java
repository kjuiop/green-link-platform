package com.greenlink.shop.adapter.out.persistence.deposit;

import com.greenlink.shopcore.domain.deposit.model.DepositStatus;
import com.greenlink.shopcore.domain.deposit.model.OrderAllocation;
import com.greenlink.shopcore.domain.deposit.model.OrderReceivable;
import com.greenlink.shopcore.domain.deposit.model.ReceivablePage;
import com.greenlink.shopcore.domain.deposit.model.ShopDeposit;
import com.greenlink.shopcore.domain.deposit.model.ShopDepositPage;
import com.greenlink.shopcore.domain.deposit.port.ShopDepositRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
class ShopDepositPersistenceAdapter implements ShopDepositRepository {

    private final ShopDepositJpaRepository jpaRepository;

    ShopDepositPersistenceAdapter(ShopDepositJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public ShopDeposit save(ShopDeposit deposit) {
        ShopDepositJpaEntity entity;
        if (deposit.getId() == null) {
            entity = ShopDepositJpaEntity.from(deposit);
        } else {
            entity = jpaRepository.findById(deposit.getId()).orElseThrow();
            entity.apply(deposit);
        }
        return jpaRepository.saveAndFlush(entity).toDomain();
    }

    @Override
    public Optional<ShopDeposit> findByIdAndBrandId(Long id, Long brandId) {
        return jpaRepository.findByIdAndBrandId(id, brandId).map(ShopDepositJpaEntity::toDomain);
    }

    @Override
    public Optional<ShopDeposit> findByIdForUpdate(Long id) {
        return jpaRepository.findByIdForUpdate(id).map(ShopDepositJpaEntity::toDomain);
    }

    @Override
    public ShopDepositPage findByReceivedOn(Long brandId, LocalDate from, LocalDate to, int page, int size) {
        Page<ShopDepositJpaEntity> result = jpaRepository.findByBrandIdAndReceivedOnGreaterThanEqualAndReceivedOnLessThan(
            brandId, from, to, PageRequest.of(page, size, Sort.by(Sort.Order.desc("receivedOn"), Sort.Order.desc("id"))));
        return new ShopDepositPage(result.getContent().stream().map(ShopDepositJpaEntity::toDomain).toList(),
            result.getTotalElements(), jpaRepository.sumActiveAmount(brandId, from, to));
    }

    @Override
    public long sumActiveAmount(Long brandId, LocalDate from, LocalDate to) {
        return jpaRepository.sumActiveAmount(brandId, from, to);
    }

    @Override
    public Map<Long, Long> allocatedByOrder(Collection<Long> orderIds) {
        if (orderIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Long> out = new HashMap<>();
        for (Object[] r : jpaRepository.sumAllocatedByOrder(orderIds)) {
            out.put((Long) r[0], ((Number) r[1]).longValue());
        }
        return out;
    }

    @Override
    public List<OrderAllocation> allocationsOfOrder(Long orderId) {
        return jpaRepository.findAllocationsOfOrder(orderId).stream().map(a -> new OrderAllocation(a.getId(),
            a.getDeposit().getId(), a.getDeposit().getReceivedOn(), a.getDeposit().getMethod(),
            a.getDeposit().getDepositorName(), a.getAmount(), a.getCreatedAt(),
            a.getReleasedAt() == null && a.getDeposit().getStatus() == DepositStatus.ACTIVE)).toList();
    }

    @Override
    public ReceivablePage findReceivables(Long brandId, Long customerId, int page, int size) {
        long customer = customerId == null ? 0L : customerId;
        List<OrderReceivable> items = jpaRepository.findReceivables(brandId, customer, size, (long) page * size)
            .stream().map(r -> new OrderReceivable(((Number) r[0]).longValue(), ((Number) r[2]).longValue(),
                ((Number) r[3]).longValue())).toList();
        Object[] sums = jpaRepository.sumReceivables(brandId, customer).getFirst();
        return new ReceivablePage(items, ((Number) sums[0]).longValue(), ((Number) sums[1]).longValue());
    }

    @Override
    public List<ShopDeposit> findByCustomer(Long brandId, Long customerId) {
        return jpaRepository.findByBrandIdAndCustomerIdOrderByReceivedOnAscIdAsc(brandId, customerId).stream()
            .map(ShopDepositJpaEntity::toDomain).toList();
    }
}
