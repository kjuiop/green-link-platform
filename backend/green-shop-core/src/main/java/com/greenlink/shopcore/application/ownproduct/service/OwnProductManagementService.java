package com.greenlink.shopcore.application.ownproduct.service;

import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.ownproduct.port.ProductPhotoStorage;
import com.greenlink.shopcore.application.ownproduct.usecase.OwnProductManagementUseCase;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProduct;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductFilter;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductPage;
import com.greenlink.shopcore.domain.ownproduct.port.OwnProductRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/** 트랜잭션 없음: 브랜드 접근·검증·수정자 이름(온우림 호출)을 먼저 끝내고 {@link OwnProductWriter} 가 저장+감사 */
@Service
public class OwnProductManagementService implements OwnProductManagementUseCase {

    private static final Logger log = LoggerFactory.getLogger(OwnProductManagementService.class);
    static final int MAX_SIZE = 100;
    /** 대표 사진 최대 크기(multipart 설정 10MB 와 같게) */
    static final int PHOTO_MAX_BYTES = 10 * 1024 * 1024;

    private final OwnProductRepository repository;
    private final OwnProductWriter writer;
    private final BrandAccessUseCase brandAccess;
    private final IdentityVerifier identityVerifier;
    private final ProductPhotoStorage photoStorage;
    private final Clock clock;

    public OwnProductManagementService(OwnProductRepository repository, OwnProductWriter writer,
                                       BrandAccessUseCase brandAccess, IdentityVerifier identityVerifier,
                                       ProductPhotoStorage photoStorage, Clock clock) {
        this.repository = repository;
        this.photoStorage = photoStorage;
        this.writer = writer;
        this.brandAccess = brandAccess;
        this.identityVerifier = identityVerifier;
        this.clock = clock;
    }

    @Override
    public OwnProductPage list(ManagementActor actor, Long brandId, OwnProductFilter filter, int page, int size) {
        requireAccess(actor, brandId);
        return repository.search(brandId, filter == null ? OwnProductFilter.ALL : filter, Math.max(page, 0),
            Math.min(Math.max(size, 1), MAX_SIZE));
    }

    @Override
    public OwnProduct create(ManagementActor actor, Long brandId, OwnProduct.Fields fields) {
        requireAccess(actor, brandId);
        OwnProduct product = OwnProduct.create(brandId, fields, adminName(actor.adminId()), LocalDateTime.now(clock));
        requireFreeCode(brandId, product.getCode());
        try {
            return writer.create(product);
        } catch (DataIntegrityViolationException e) {
            // 같은 코드를 동시에 등록한 경우
            throw new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_CODE_DUPLICATE);
        }
    }

    @Override
    public OwnProduct update(ManagementActor actor, Long brandId, Long productId, OwnProduct.Fields fields) {
        requireAccess(actor, brandId);
        OwnProduct product = find(brandId, productId);
        String codeBefore = product.getCode();
        List<String> changes = product.update(fields, adminName(actor.adminId()), LocalDateTime.now(clock));
        if (changes.isEmpty()) {
            return product;
        }
        if (!Objects.equals(codeBefore, product.getCode())) {
            requireFreeCode(brandId, product.getCode());
        }
        try {
            return writer.update(product, changes);
        } catch (DataIntegrityViolationException e) {
            throw new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_CODE_DUPLICATE);
        }
    }

    @Override
    public OwnProduct setActive(ManagementActor actor, Long brandId, Long productId, boolean active) {
        requireAccess(actor, brandId);
        OwnProduct product = find(brandId, productId);
        if (!product.changeActive(active, adminName(actor.adminId()), LocalDateTime.now(clock))) {
            return product;
        }
        return writer.changeActive(product);
    }

    /**
     * S3 업로드는 트랜잭션 밖에서 먼저 하고, writer 가 key 저장 + 감사.
     * 저장이 실패하면 방금 올린 파일을 지우고, 성공하면 예전 파일을 지운다(실패는 로그만 — 고아 파일만 남는다).
     */
    @Override
    public OwnProduct uploadPhoto(ManagementActor actor, Long brandId, Long productId, byte[] content) {
        requireAccess(actor, brandId);
        if (content == null || content.length == 0 || content.length > PHOTO_MAX_BYTES) {
            throw new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_PHOTO_INVALID);
        }
        OwnProduct product = find(brandId, productId);
        String adminName = adminName(actor.adminId());
        String newKey = photoStorage.store(brandId, content);
        OwnProduct saved;
        String oldKey;
        try {
            oldKey = product.changePhoto(newKey, adminName, LocalDateTime.now(clock));
            saved = writer.changePhoto(product, oldKey == null ? "사진 등록" : "사진 변경");
        } catch (RuntimeException e) {
            deleteQuietly(newKey);
            throw e;
        }
        deleteQuietly(oldKey);
        return saved;
    }

    @Override
    public OwnProduct deletePhoto(ManagementActor actor, Long brandId, Long productId) {
        requireAccess(actor, brandId);
        OwnProduct product = find(brandId, productId);
        String oldKey = product.clearPhoto(adminName(actor.adminId()), LocalDateTime.now(clock));
        if (oldKey == null) {
            return product;
        }
        OwnProduct saved = writer.changePhoto(product, "사진 삭제");
        deleteQuietly(oldKey);
        return saved;
    }

    private void deleteQuietly(String key) {
        if (key == null) {
            return;
        }
        try {
            photoStorage.delete(key);
        } catch (RuntimeException e) {
            log.warn("자체 상품 사진 삭제 실패(파일만 남음): key={}, {}", key, e.getMessage());
        }
    }

    private void requireFreeCode(Long brandId, String code) {
        if (code != null && repository.existsByBrandIdAndCode(brandId, code)) {
            throw new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_CODE_DUPLICATE);
        }
    }

    private OwnProduct find(Long brandId, Long productId) {
        return repository.findByIdAndBrandId(productId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_NOT_FOUND));
    }

    private String adminName(Long adminId) {
        try {
            return identityVerifier.getAccount(adminId).name();
        } catch (RuntimeException e) {
            log.warn("수정자 이름 조회 실패, 이름 없이 저장합니다: {}", e.getMessage());
            return null;
        }
    }

    private void requireAccess(ManagementActor actor, Long brandId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
    }
}
