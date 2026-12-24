package com.greenlink.shopcore.application.ownproduct;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.ownproduct.service.OwnProductManagementService;
import com.greenlink.shopcore.application.ownproduct.service.OwnProductWriter;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProduct;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductCategory;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductFilter;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductPage;
import com.greenlink.shopcore.domain.ownproduct.port.OwnProductRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OwnProductManagementServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 10, 0);
    private static final ManagementActor ACTOR = new ManagementActor(10L, 7L, ShopRole.BRAND_ADMIN);

    @Mock OwnProductRepository repository;
    @Mock AuditRecorder audit;
    @Mock BrandAccessUseCase brandAccess;
    @Mock IdentityVerifier identityVerifier;
    @Mock com.greenlink.shopcore.application.ownproduct.port.ProductPhotoStorage photoStorage;
    OwnProductManagementService service;

    @BeforeEach
    void setUp() {
        service = new OwnProductManagementService(repository, new OwnProductWriter(repository, audit), brandAccess,
            identityVerifier, photoStorage, Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
        lenient().when(identityVerifier.getAccount(10L))
            .thenReturn(new com.greenlink.shopcore.application.auth.dto.VerifiedIdentity(10L, "staff", "김관리", 7L, "회사", true, true, true, false));
        lenient().when(repository.save(any())).thenAnswer(inv -> withId(inv.getArgument(0), 3L));
    }

    private static OwnProduct withId(OwnProduct p, long id) {
        return OwnProduct.restore(id, p.getBrandId(), p.getCode(), p.getName(), p.getCategory(), p.getSpec(),
            p.getSalePrice(), p.getCost(), p.getMemo(), p.isActive(), p.getCreatedAt(), p.getUpdatedAt(),
            p.getUpdatedByName(), p.getPhotoKey());
    }

    private static OwnProduct.Fields fields(String code, long price) {
        return new OwnProduct.Fields(code, "근조 3단", OwnProductCategory.FUNERAL_WREATH, "특대", price, null, null);
    }

    private static OwnProduct stored(String code) {
        return OwnProduct.restore(3L, 1L, code, "근조 3단", OwnProductCategory.FUNERAL_WREATH, "특대", 120000L, null,
            null, true, NOW.minusDays(1), NOW.minusDays(1), "이직원");
    }

    private static void assertCode(Runnable r, ShopErrorCode code) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    private AuditEntry auditEntry() {
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        return entry.getValue();
    }

    @Test
    void 등록하면_등록자_이름을_남기고_감사_로그를_쓴다() {
        given(repository.existsByBrandIdAndCode(1L, "W-01")).willReturn(false);

        OwnProduct p = service.create(ACTOR, 1L, fields("W-01", 120000L));

        assertThat(p.getId()).isEqualTo(3L);
        assertThat(p.getUpdatedByName()).isEqualTo("김관리");
        verify(brandAccess).requireAccess(10L, ShopRole.BRAND_ADMIN, 7L, 1L);
        AuditEntry e = auditEntry();
        assertThat(e.action()).isEqualTo(AuditAction.PRODUCT_CREATE);
        assertThat(e.summary()).isEqualTo("근조 3단(W-01) · 근조화환 · 120,000원");
    }

    @Test
    void 같은_브랜드에_같은_코드가_있으면_거부한다() {
        given(repository.existsByBrandIdAndCode(1L, "W-01")).willReturn(true);
        assertCode(() -> service.create(ACTOR, 1L, fields("W-01", 120000L)), ShopErrorCode.OWN_PRODUCT_CODE_DUPLICATE);
        verify(repository, never()).save(any());
    }

    @Test
    void 동시에_같은_코드로_등록돼_저장이_충돌해도_같은_안내() {
        given(repository.existsByBrandIdAndCode(1L, "W-01")).willReturn(false);
        willThrow(new DataIntegrityViolationException("dup")).given(repository).save(any());
        assertCode(() -> service.create(ACTOR, 1L, fields("W-01", 120000L)), ShopErrorCode.OWN_PRODUCT_CODE_DUPLICATE);
    }

    @Test
    void 코드가_없으면_중복을_보지_않는다() {
        service.create(ACTOR, 1L, fields(null, 120000L));
        verify(repository, never()).existsByBrandIdAndCode(any(), any());
    }

    @Test
    void 수정하면_바뀐_항목을_감사_로그에_남긴다() {
        given(repository.findByIdAndBrandId(3L, 1L)).willReturn(Optional.of(stored("W-01")));

        OwnProduct p = service.update(ACTOR, 1L, 3L, fields("W-01", 130000L));

        assertThat(p.getSalePrice()).isEqualTo(130000L);
        verify(repository, never()).existsByBrandIdAndCode(any(), any());
        assertThat(auditEntry().summary()).isEqualTo("근조 3단(W-01) 수정: 판매가 120,000원→130,000원");
    }

    @Test
    void 코드를_다른_상품이_쓰는_코드로_바꾸면_거부한다() {
        given(repository.findByIdAndBrandId(3L, 1L)).willReturn(Optional.of(stored("W-01")));
        given(repository.existsByBrandIdAndCode(1L, "W-02")).willReturn(true);
        assertCode(() -> service.update(ACTOR, 1L, 3L, fields("W-02", 120000L)), ShopErrorCode.OWN_PRODUCT_CODE_DUPLICATE);
        verify(repository, never()).save(any());
    }

    @Test
    void 바뀐_게_없으면_저장도_로그도_없다() {
        given(repository.findByIdAndBrandId(3L, 1L)).willReturn(Optional.of(stored("W-01")));
        service.update(ACTOR, 1L, 3L, fields("W-01", 120000L));
        verify(repository, never()).save(any());
        verify(audit, never()).record(any());
    }

    @Test
    void 다른_브랜드_상품은_찾을_수_없다() {
        given(repository.findByIdAndBrandId(3L, 2L)).willReturn(Optional.empty());
        assertCode(() -> service.update(ACTOR, 2L, 3L, fields("W-01", 120000L)), ShopErrorCode.OWN_PRODUCT_NOT_FOUND);
        assertCode(() -> service.setActive(ACTOR, 2L, 3L, false), ShopErrorCode.OWN_PRODUCT_NOT_FOUND);
    }

    @Test
    void 브랜드_접근이_막히면_아무것도_하지_않는다() {
        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED))
            .given(brandAccess).requireAccess(10L, ShopRole.BRAND_ADMIN, 7L, 2L);
        assertCode(() -> service.create(ACTOR, 2L, fields(null, 1000L)), ShopErrorCode.BRAND_ACCESS_DENIED);
        assertCode(() -> service.list(ACTOR, 2L, null, 0, 20), ShopErrorCode.BRAND_ACCESS_DENIED);
        verify(repository, never()).save(any());
        verify(repository, never()).search(any(), any(), eq(0), eq(20));
    }

    @Test
    void 중지하면_감사_로그를_쓰고_이미_그_상태면_아무것도_안_한다() {
        given(repository.findByIdAndBrandId(3L, 1L)).willReturn(Optional.of(stored(null)));

        assertThat(service.setActive(ACTOR, 1L, 3L, false).isActive()).isFalse();
        AuditEntry e = auditEntry();
        assertThat(e.action()).isEqualTo(AuditAction.PRODUCT_ACTIVE);
        assertThat(e.summary()).isEqualTo("근조 3단 사용 중지");

        // 같은 객체가 이미 중지 상태 — 다시 중지해도 저장하지 않는다
        org.mockito.Mockito.clearInvocations(repository, audit);
        service.setActive(ACTOR, 1L, 3L, false);
        verify(repository, never()).save(any());
        verify(audit, never()).record(any());
    }

    @Test
    void 목록은_크기를_1에서_100으로_맞추고_조건이_없으면_전체() {
        given(repository.search(1L, OwnProductFilter.ALL, 0, 100)).willReturn(new OwnProductPage(List.of(), 0, 0, 100));
        assertThat(service.list(ACTOR, 1L, null, -1, 500).size()).isEqualTo(100);
    }

    @Test
    void 수정자_이름을_못_가져와도_저장한다() {
        given(identityVerifier.getAccount(10L)).willThrow(new RuntimeException("down"));
        assertThat(service.create(ACTOR, 1L, fields(null, 1000L)).getUpdatedByName()).isNull();
    }

    private static OwnProduct withPhoto(String key) {
        return OwnProduct.restore(3L, 1L, "W-01", "근조 3단", OwnProductCategory.FUNERAL_WREATH, "특대", 120000L, null,
            null, true, NOW.minusDays(1), NOW.minusDays(1), "이직원", key);
    }

    private static final byte[] IMAGE = {1, 2, 3};

    @Test
    void 사진을_처음_올리면_저장하고_사진_등록을_남긴다() {
        given(repository.findByIdAndBrandId(3L, 1L)).willReturn(Optional.of(withPhoto(null)));
        given(photoStorage.store(1L, IMAGE)).willReturn("shop/own-products/1/new.jpg");

        OwnProduct p = service.uploadPhoto(ACTOR, 1L, 3L, IMAGE);

        assertThat(p.getPhotoKey()).isEqualTo("shop/own-products/1/new.jpg");
        assertThat(p.getUpdatedByName()).isEqualTo("김관리");
        AuditEntry e = auditEntry();
        assertThat(e.action()).isEqualTo(AuditAction.PRODUCT_PHOTO);
        assertThat(e.summary()).isEqualTo("근조 3단(W-01) 사진 등록");
        verify(photoStorage, never()).delete(any());
    }

    @Test
    void 사진을_바꾸면_저장_후_예전_사진을_지운다() {
        given(repository.findByIdAndBrandId(3L, 1L)).willReturn(Optional.of(withPhoto("shop/own-products/1/old.jpg")));
        given(photoStorage.store(1L, IMAGE)).willReturn("shop/own-products/1/new.jpg");

        service.uploadPhoto(ACTOR, 1L, 3L, IMAGE);

        assertThat(auditEntry().summary()).isEqualTo("근조 3단(W-01) 사진 변경");
        org.mockito.InOrder order = org.mockito.Mockito.inOrder(repository, photoStorage);
        order.verify(repository).save(any());
        order.verify(photoStorage).delete("shop/own-products/1/old.jpg");
    }

    @Test
    void 저장이_실패하면_방금_올린_사진을_지우고_예외를_그대로_던진다() {
        given(repository.findByIdAndBrandId(3L, 1L)).willReturn(Optional.of(withPhoto("shop/own-products/1/old.jpg")));
        given(photoStorage.store(1L, IMAGE)).willReturn("shop/own-products/1/new.jpg");
        willThrow(new IllegalStateException("db down")).given(repository).save(any());

        assertThatThrownBy(() -> service.uploadPhoto(ACTOR, 1L, 3L, IMAGE)).isInstanceOf(IllegalStateException.class);

        verify(photoStorage).delete("shop/own-products/1/new.jpg");
        verify(photoStorage, never()).delete("shop/own-products/1/old.jpg");
    }

    @Test
    void 예전_사진_삭제가_실패해도_바꾸기는_성공이다() {
        given(repository.findByIdAndBrandId(3L, 1L)).willReturn(Optional.of(withPhoto("shop/own-products/1/old.jpg")));
        given(photoStorage.store(1L, IMAGE)).willReturn("shop/own-products/1/new.jpg");
        willThrow(new RuntimeException("s3")).given(photoStorage).delete("shop/own-products/1/old.jpg");

        assertThat(service.uploadPhoto(ACTOR, 1L, 3L, IMAGE).getPhotoKey()).isEqualTo("shop/own-products/1/new.jpg");
    }

    @Test
    void 빈_파일이나_10MB_넘는_파일은_올리지_않는다() {
        assertCode(() -> service.uploadPhoto(ACTOR, 1L, 3L, new byte[0]), ShopErrorCode.OWN_PRODUCT_PHOTO_INVALID);
        assertCode(() -> service.uploadPhoto(ACTOR, 1L, 3L, null), ShopErrorCode.OWN_PRODUCT_PHOTO_INVALID);
        assertCode(() -> service.uploadPhoto(ACTOR, 1L, 3L, new byte[10 * 1024 * 1024 + 1]),
            ShopErrorCode.OWN_PRODUCT_PHOTO_INVALID);
        org.mockito.Mockito.verifyNoInteractions(photoStorage);
    }

    @Test
    void 다른_브랜드_상품이면_올리기_전에_거부한다() {
        given(repository.findByIdAndBrandId(3L, 2L)).willReturn(Optional.empty());
        assertCode(() -> service.uploadPhoto(ACTOR, 2L, 3L, IMAGE), ShopErrorCode.OWN_PRODUCT_NOT_FOUND);
        org.mockito.Mockito.verifyNoInteractions(photoStorage);
    }

    @Test
    void 브랜드_접근이_없으면_올리지_않는다() {
        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED)).given(brandAccess)
            .requireAccess(10L, ShopRole.BRAND_ADMIN, 7L, 2L);
        assertCode(() -> service.uploadPhoto(ACTOR, 2L, 3L, IMAGE), ShopErrorCode.BRAND_ACCESS_DENIED);
        org.mockito.Mockito.verifyNoInteractions(photoStorage);
    }

    @Test
    void 저장소가_준비되지_않았으면_상품은_그대로다() {
        given(repository.findByIdAndBrandId(3L, 1L)).willReturn(Optional.of(withPhoto(null)));
        willThrow(new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_PHOTO_UNAVAILABLE)).given(photoStorage)
            .store(1L, IMAGE);
        assertCode(() -> service.uploadPhoto(ACTOR, 1L, 3L, IMAGE), ShopErrorCode.OWN_PRODUCT_PHOTO_UNAVAILABLE);
        verify(repository, never()).save(any());
    }

    @Test
    void 사진을_지우면_감사_후_파일을_지우고_없으면_아무것도_안_한다() {
        given(repository.findByIdAndBrandId(3L, 1L)).willReturn(Optional.of(withPhoto("shop/own-products/1/old.jpg")));
        OwnProduct p = service.deletePhoto(ACTOR, 1L, 3L);
        assertThat(p.getPhotoKey()).isNull();
        assertThat(auditEntry().summary()).isEqualTo("근조 3단(W-01) 사진 삭제");
        verify(photoStorage).delete("shop/own-products/1/old.jpg");

        org.mockito.Mockito.clearInvocations(repository, photoStorage, audit);
        given(repository.findByIdAndBrandId(3L, 1L)).willReturn(Optional.of(withPhoto(null)));
        service.deletePhoto(ACTOR, 1L, 3L);
        verify(repository, never()).save(any());
        org.mockito.Mockito.verifyNoInteractions(photoStorage, audit);
    }
}
