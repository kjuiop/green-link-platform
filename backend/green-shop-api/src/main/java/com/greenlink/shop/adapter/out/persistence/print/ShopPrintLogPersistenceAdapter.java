package com.greenlink.shop.adapter.out.persistence.print;

import com.greenlink.shopcore.domain.print.model.PrintDocType;
import com.greenlink.shopcore.domain.print.model.PrintLog;
import com.greenlink.shopcore.domain.print.model.PrintStatus;
import com.greenlink.shopcore.domain.print.port.PrintLogRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
class ShopPrintLogPersistenceAdapter implements PrintLogRepository {

    private final ShopPrintLogJpaRepository jpaRepository;

    ShopPrintLogPersistenceAdapter(ShopPrintLogJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public PrintLog save(PrintLog log) {
        ShopPrintLogJpaEntity e;
        if (log.getId() == null) {
            e = ShopPrintLogJpaEntity.from(log);
        } else {
            e = jpaRepository.findById(log.getId()).orElseThrow();
            e.apply(log);
        }
        return jpaRepository.save(e).toDomain();
    }

    @Override
    public Optional<PrintLog> findByIdAndBrandId(Long id, Long brandId) {
        return jpaRepository.findByIdAndBrandId(id, brandId).map(ShopPrintLogJpaEntity::toDomain);
    }

    @Override
    public List<PrintLog> findAllByBrandIdAndOrderId(Long brandId, Long orderId) {
        return jpaRepository.findAllByBrandIdAndOrderIdOrderByIdDesc(brandId, orderId).stream()
            .map(ShopPrintLogJpaEntity::toDomain).toList();
    }

    @Override
    public boolean existsPrinted(Long brandId, Long orderId, PrintDocType docType) {
        return jpaRepository.existsByBrandIdAndOrderIdAndDocTypeAndStatus(brandId, orderId, docType, PrintStatus.PRINTED);
    }
}
