package com.greenlink.shop.adapter.out.persistence.customer;

import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerPage;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
@Transactional
class ShopCustomerPersistenceAdapter implements ShopCustomerRepository {

    private static final char ESCAPE = '\\';
    private static final int PHONE_BATCH = 1000;

    private final ShopCustomerJpaRepository jpaRepository;

    ShopCustomerPersistenceAdapter(ShopCustomerJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public ShopCustomer save(ShopCustomer customer) {
        if (customer.getId() == null) {
            // 바로 insert 해 유니크 충돌을 여기서 드러낸다(호출한 쪽이 다시 찾는다)
            return jpaRepository.saveAndFlush(ShopCustomerJpaEntity.from(customer)).toDomain();
        }
        ShopCustomerJpaEntity entity = jpaRepository.findById(customer.getId()).orElseThrow();
        entity.applyOrder(customer);
        return jpaRepository.save(entity).toDomain();
    }

    @Override
    public ShopCustomer saveMember(ShopCustomer customer) {
        if (customer.getId() == null) {
            return jpaRepository.saveAndFlush(ShopCustomerJpaEntity.from(customer)).toDomain();
        }
        ShopCustomerJpaEntity entity = jpaRepository.findById(customer.getId()).orElseThrow();
        entity.applyMember(customer);
        // 바로 반영해 아이디 유니크 충돌을 여기서 드러낸다
        return jpaRepository.saveAndFlush(entity).toDomain();
    }

    @Override
    public void saveLoginState(ShopCustomer customer) {
        ShopCustomerJpaEntity entity = jpaRepository.findById(customer.getId()).orElseThrow();
        entity.applyLoginState(customer);
        jpaRepository.save(entity);
    }

    @Override
    public void saveWithdrawal(ShopCustomer customer) {
        ShopCustomerJpaEntity entity = jpaRepository.findById(customer.getId()).orElseThrow();
        entity.applyWithdrawal(customer);
        jpaRepository.save(entity);
    }

    @Override
    public void savePhone(ShopCustomer customer) {
        ShopCustomerJpaEntity entity = jpaRepository.findById(customer.getId()).orElseThrow();
        entity.applyPhone(customer);
        // 바로 반영해 번호 유니크 충돌을 여기서 드러낸다
        jpaRepository.saveAndFlush(entity);
    }

    @Override
    public void deleteGuest(ShopCustomer guest) {
        jpaRepository.deleteById(guest.getId());
        jpaRepository.flush();
    }

    @Override
    public void savePassword(ShopCustomer customer) {
        ShopCustomerJpaEntity entity = jpaRepository.findById(customer.getId()).orElseThrow();
        entity.applyPassword(customer);
        jpaRepository.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ShopCustomer> findByBrandIdAndLoginId(Long brandId, String loginId) {
        return jpaRepository.findByBrandIdAndLoginId(brandId, loginId).map(ShopCustomerJpaEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ShopCustomer> findByBrandIdAndKakaoId(Long brandId, String kakaoId) {
        return jpaRepository.findByBrandIdAndKakaoId(brandId, kakaoId).map(ShopCustomerJpaEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByBrandIdAndLoginId(Long brandId, String loginId) {
        return jpaRepository.existsByBrandIdAndLoginId(brandId, loginId);
    }

    @Override
    public ShopCustomer saveMemo(ShopCustomer customer) {
        ShopCustomerJpaEntity entity = jpaRepository.findById(customer.getId()).orElseThrow();
        entity.applyMemo(customer);
        return jpaRepository.save(entity).toDomain();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ShopCustomer> findByBrandIdAndPhone(Long brandId, String phone) {
        return jpaRepository.findByBrandIdAndPhone(brandId, phone).map(ShopCustomerJpaEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ShopCustomer> findByIdAndBrandId(Long id, Long brandId) {
        return jpaRepository.findByIdAndBrandId(id, brandId).map(ShopCustomerJpaEntity::toDomain);
    }

    @Override
    public List<ShopCustomer> findAllByBrandIdAndIdIn(Long brandId, java.util.Collection<Long> ids) {
        return ids.isEmpty() ? List.of()
            : jpaRepository.findAllByBrandIdAndIdIn(brandId, ids).stream().map(ShopCustomerJpaEntity::toDomain).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ShopCustomerPage search(Long brandId, String keyword, ShopCustomerSegment segment,
                                   int page, int size) {
        Specification<ShopCustomerJpaEntity> spec = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            where.add(cb.equal(root.get("brandId"), brandId));
            if (segment != null) {
                where.add(cb.equal(root.get("segment"), segment));
            }
            String kw = keyword == null ? "" : keyword.trim();
            if (!kw.isEmpty()) {
                List<Predicate> any = new ArrayList<>();
                any.add(cb.like(root.get("name"), contains(kw), ESCAPE));
                any.add(cb.like(root.get("companyName"), contains(kw), ESCAPE));
                String digits = kw.replaceAll("\\D", "");
                if (!digits.isEmpty()) {
                    any.add(cb.like(root.get("phone"), contains(digits), ESCAPE));
                    any.add(cb.like(root.get("bizNo"), contains(digits), ESCAPE));
                }
                where.add(cb.or(any.toArray(new Predicate[0])));
            }
            return cb.and(where.toArray(new Predicate[0]));
        };
        Sort sort = Sort.by(Sort.Order.desc("lastOrderAt"), Sort.Order.desc("id"));
        Page<ShopCustomerJpaEntity> result = jpaRepository.findAll(spec, PageRequest.of(page, size, sort));
        return new ShopCustomerPage(result.getContent().stream().map(ShopCustomerJpaEntity::toDomain).toList(),
            result.getTotalElements(), page, size);
    }

    @Override
    public ShopCustomer register(ShopCustomer customer) {
        // 바로 insert 해 전화번호 유니크 충돌을 여기서 드러낸다
        return jpaRepository.saveAndFlush(ShopCustomerJpaEntity.from(customer)).toDomain();
    }

    @Override
    public ShopCustomer saveProfile(ShopCustomer customer) {
        ShopCustomerJpaEntity entity = jpaRepository.findById(customer.getId()).orElseThrow();
        entity.applyProfile(customer);
        return jpaRepository.save(entity).toDomain();
    }

    /** IN 목록이 너무 길지 않게 1,000개씩 나눠 찾는다 */
    @Override
    @Transactional(readOnly = true)
    public List<ShopCustomer> findAllByBrandIdAndPhoneIn(Long brandId, java.util.Collection<String> phones) {
        List<String> all = new ArrayList<>(new java.util.LinkedHashSet<>(phones));
        List<ShopCustomer> out = new ArrayList<>();
        for (int i = 0; i < all.size(); i += PHONE_BATCH) {
            jpaRepository.findAllByBrandIdAndPhoneIn(brandId, all.subList(i, Math.min(all.size(), i + PHONE_BATCH)))
                .forEach(e -> out.add(e.toDomain()));
        }
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShopCustomer> findByBrandIdAndBizNo(Long brandId, String bizNo, int limit) {
        return jpaRepository.findByBrandIdAndBizNo(brandId, bizNo,
                PageRequest.of(0, limit, Sort.by(Sort.Order.desc("id"))))
            .stream().map(ShopCustomerJpaEntity::toDomain).toList();
    }

    private static String contains(String raw) {
        return "%" + raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}
