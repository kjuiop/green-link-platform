package com.greenlink.shop.adapter.out.persistence.customer;

import com.greenlink.shopcore.domain.customer.model.CustomerExtras;
import com.greenlink.shopcore.domain.customer.port.CustomerExtrasRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Repository
@Transactional
class CustomerExtrasPersistenceAdapter implements CustomerExtrasRepository {

    private static final int BATCH = 1000;

    private final ShopCustomerExtrasJpaRepository extrasRepository;
    private final ShopCustomerSenderNameJpaRepository senderRepository;

    CustomerExtrasPersistenceAdapter(ShopCustomerExtrasJpaRepository extrasRepository,
                                     ShopCustomerSenderNameJpaRepository senderRepository) {
        this.extrasRepository = extrasRepository;
        this.senderRepository = senderRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerExtras find(Long customerId) {
        return findAll(List.of(customerId)).getOrDefault(customerId, CustomerExtras.EMPTY);
    }

    /** 추가 정보가 없고 보내는 분만 있어도 결과에 넣는다 */
    @Override
    @Transactional(readOnly = true)
    public Map<Long, CustomerExtras> findAll(Collection<Long> customerIds) {
        List<Long> ids = new ArrayList<>(new HashSet<>(customerIds));
        Map<Long, CustomerExtras> out = new HashMap<>();
        for (int i = 0; i < ids.size(); i += BATCH) {
            List<Long> part = ids.subList(i, Math.min(ids.size(), i + BATCH));
            Map<Long, List<String>> senders = new HashMap<>();
            senderRepository.findAllByCustomerIdInOrderByCustomerIdAscSortOrderAsc(part)
                .forEach(s -> senders.computeIfAbsent(s.getCustomerId(), k -> new ArrayList<>()).add(s.getName()));
            Set<Long> seen = new HashSet<>();
            for (ShopCustomerExtrasJpaEntity e : extrasRepository.findAllByCustomerIdIn(part)) {
                out.put(e.getCustomerId(), e.toDomain(senders.getOrDefault(e.getCustomerId(), List.of())));
                seen.add(e.getCustomerId());
            }
            senders.forEach((id, names) -> {
                if (!seen.contains(id)) {
                    out.put(id, new CustomerExtras(null, null, null, null, null, null, null, null, null, null, null,
                        null, null, null, null, null, names));
                }
            });
        }
        return out;
    }

    @Override
    public void save(Long brandId, Long customerId, CustomerExtras extras) {
        ShopCustomerExtrasJpaEntity entity = extrasRepository.findById(customerId)
            .orElseGet(() -> ShopCustomerExtrasJpaEntity.of(brandId, customerId));
        entity.apply(extras);
        extrasRepository.save(entity);
        senderRepository.deleteByCustomerId(customerId);
        List<ShopCustomerSenderNameJpaEntity> rows = new ArrayList<>();
        List<String> names = extras.senderNames();
        for (int i = 0; i < names.size(); i++) {
            rows.add(ShopCustomerSenderNameJpaEntity.of(brandId, customerId, i + 1, names.get(i)));
        }
        senderRepository.saveAll(rows);
    }
}
