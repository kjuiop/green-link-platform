package com.greenlink.shopcore.application.ownproduct.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProduct;
import com.greenlink.shopcore.domain.ownproduct.port.OwnProductRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 자체 상품 저장(#1099): 저장과 감사 로그를 한 트랜잭션으로.
 * 서비스와 다른 빈이라 프록시를 거친다(#1053). 외부 호출(수정자 이름)은 서비스가 미리 끝낸다.
 */
@Component
public class OwnProductWriter {

    static final String TARGET = "PRODUCT";

    private final OwnProductRepository repository;
    private final AuditRecorder audit;

    public OwnProductWriter(OwnProductRepository repository, AuditRecorder audit) {
        this.repository = repository;
        this.audit = audit;
    }

    /** 상품코드가 겹치면 DataIntegrityViolationException(서비스가 SHOP_PRODUCT_003 으로 바꾼다) */
    @Transactional
    public OwnProduct create(OwnProduct product) {
        OwnProduct saved = repository.save(product);
        audit.record(AuditEntry.of(AuditAction.PRODUCT_CREATE, null, saved.getBrandId(), TARGET, saved.getId(),
            label(saved) + " · " + saved.getCategory().label() + " · " + String.format("%,d원", saved.getSalePrice())));
        return saved;
    }

    @Transactional
    public OwnProduct update(OwnProduct product, List<String> changes) {
        OwnProduct saved = repository.save(product);
        audit.record(AuditEntry.of(AuditAction.PRODUCT_UPDATE, null, saved.getBrandId(), TARGET, saved.getId(),
            label(saved) + " 수정: " + String.join(", ", changes)));
        return saved;
    }

    @Transactional
    public OwnProduct changeActive(OwnProduct product) {
        OwnProduct saved = repository.save(product);
        audit.record(AuditEntry.of(AuditAction.PRODUCT_ACTIVE, null, saved.getBrandId(), TARGET, saved.getId(),
            label(saved) + (saved.isActive() ? " 다시 사용" : " 사용 중지")));
        return saved;
    }

    /** 사진 key 저장 + 감사. what: "사진 등록"·"사진 변경"·"사진 삭제" */
    @Transactional
    public OwnProduct changePhoto(OwnProduct product, String what) {
        OwnProduct saved = repository.save(product);
        audit.record(AuditEntry.of(AuditAction.PRODUCT_PHOTO, null, saved.getBrandId(), TARGET, saved.getId(),
            label(saved) + " " + what));
        return saved;
    }

    private static String label(OwnProduct p) {
        return p.getCode() == null ? p.getName() : p.getName() + "(" + p.getCode() + ")";
    }
}
