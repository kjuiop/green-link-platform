package com.greenlink.shopcore.application.salesetting;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.salesetting.dto.CatalogSnapshot;
import com.greenlink.shopcore.application.salesetting.dto.SyncResult;
import com.greenlink.shopcore.application.salesetting.dto.SyncSummary;
import com.greenlink.shopcore.application.salesetting.port.OnurimCatalogGateway;
import com.greenlink.shopcore.application.salesetting.service.BrandSaleSettingSyncService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.model.OnurimProductSnapshot;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.domain.vendorregion.model.VendorRegion;
import com.greenlink.shopcore.domain.vendorregion.port.VendorRegionRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BrandSaleSettingSyncServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), ZoneId.of("Asia/Seoul"));
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 10, 0);
    private static final ManagementActor ACTOR = new ManagementActor(50L, 7L, ShopRole.PARTNER_ADMIN);

    @Mock ShopBrandRepository brandRepository;
    @Mock BrandSaleSettingRepository repository;
    @Mock OnurimCatalogGateway gateway;
    @Mock VendorRegionRepository regionRepository;
    @Mock BrandAccessUseCase brandAccess;
    @Captor ArgumentCaptor<Collection<BrandSaleSetting>> saved;

    private BrandSaleSettingSyncService service;

    @BeforeEach
    void setUp() {
        service = new BrandSaleSettingSyncService(brandRepository, repository, gateway, regionRepository, brandAccess,
            TransactionOperations.withoutTransaction(), CLOCK);
    }

    private static CatalogSnapshot.Product product(long id, long price, boolean enabled, boolean deleted, boolean vendorAvailable) {
        return new CatalogSnapshot.Product(id, 3L, "상품" + id, price, enabled, deleted, vendorAvailable, "MEMORIAL", 1, null);
    }

    private static CatalogSnapshot catalog(CatalogSnapshot.Product... products) {
        return new CatalogSnapshot(List.of(new CatalogSnapshot.Vendor(3L, "가게A", true)), List.of(products));
    }

    private static BrandSaleSetting existing(long id, long productId, long price, Long salePrice, boolean display) {
        BrandSaleSetting s = BrandSaleSetting.create(1L,
            new OnurimProductSnapshot(productId, 3L, "가게A", "상품" + productId, "MEMORIAL", 1, null, price, true, false, true), NOW.minusDays(1));
        if (salePrice != null) {
            s.changeSale(salePrice, display);
        }
        return BrandSaleSetting.of(id, 1L, productId, 3L, s.getSalePrice(), s.isDisplayYn(), "가게A", "상품" + productId,
            "MEMORIAL", 1, null, price, true, false, true, true, NOW.minusDays(1));
    }

    @Test
    void 꽃집_배송_지역을_약칭으로_맞춰_통째로_저장한다() {
        CatalogSnapshot snapshot = new CatalogSnapshot(List.of(
            new CatalogSnapshot.Vendor(3L, "가게A", true, List.of(
                new CatalogSnapshot.Region("서울특별시", "강남구"), new CatalogSnapshot.Region("서울특별시", "강남구"),
                new CatalogSnapshot.Region("세종특별자치시", "세종시"), new CatalogSnapshot.Region(" ", "어딘가"))),
            new CatalogSnapshot.Vendor(4L, "가게B", true, List.of(new CatalogSnapshot.Region("경기도", "전체")))),
            List.of());
        given(gateway.fetchSnapshot()).willReturn(snapshot);
        given(repository.findAllByBrandId(1L)).willReturn(List.of());

        service.syncBrand(ACTOR, 1L);

        verify(regionRepository).replaceAll(List.of(new VendorRegion(3L, "서울", "강남구"),
            new VendorRegion(3L, "세종", "전체"), new VendorRegion(4L, "경기", "전체")));
    }

    @Test
    void 지역_저장이_실패해도_상품_동기화는_계속한다() {
        given(gateway.fetchSnapshot()).willReturn(catalog(product(10, 53000, true, false, true)));
        given(repository.findAllByBrandId(1L)).willReturn(List.of());
        org.mockito.BDDMockito.willThrow(new RuntimeException("db")).given(regionRepository).replaceAll(any());

        SyncResult result = service.syncBrand(ACTOR, 1L);

        assertThat(result.created()).isEqualTo(1);
    }

    @Test
    void 새_상품은_노출_꺼짐_판매금액_없음으로_생성된다() {
        given(gateway.fetchSnapshot()).willReturn(catalog(product(10, 53000, true, false, true)));
        given(repository.findAllByBrandId(1L)).willReturn(List.of());

        SyncResult result = service.syncBrand(ACTOR, 1L);

        verify(repository).saveAll(saved.capture());
        BrandSaleSetting created = saved.getValue().iterator().next();
        assertThat(created.isDisplayYn()).isFalse();
        assertThat(created.getSalePrice()).isNull();
        assertThat(created.getVendorName()).isEqualTo("가게A");
        assertThat(result.created()).isEqualTo(1);
    }

    @Test
    void 이미_삭제된_새_상품은_만들지_않는다() {
        given(gateway.fetchSnapshot()).willReturn(catalog(product(10, 53000, true, true, true)));
        given(repository.findAllByBrandId(1L)).willReturn(List.of());

        SyncResult result = service.syncBrand(ACTOR, 1L);

        verify(repository, never()).saveAll(any());
        assertThat(result.created()).isZero();
    }

    @Test
    void 온우림에서_삭제되면_판매불가가_되고_행과_노출_설정은_유지된다() {
        BrandSaleSetting s = existing(100, 10, 53000, 70000L, true);
        given(gateway.fetchSnapshot()).willReturn(catalog(product(10, 53000, true, true, true)));
        given(repository.findAllByBrandId(1L)).willReturn(List.of(s));

        SyncResult result = service.syncBrand(ACTOR, 1L);

        assertThat(s.isSellable()).isFalse();
        assertThat(s.isOnurimDeleted()).isTrue();
        assertThat(s.isDisplayYn()).isTrue();
        assertThat(s.getSalePrice()).isEqualTo(70000L);
        assertThat(result.becameUnsellable()).isEqualTo(1);
        verify(repository).saveAll(any());
    }

    @Test
    void 숨김_처리되거나_수주사가_영업불가면_판매불가가_된다() {
        BrandSaleSetting hidden = existing(100, 10, 53000, 70000L, true);
        BrandSaleSetting closed = existing(101, 11, 53000, 70000L, true);
        given(gateway.fetchSnapshot()).willReturn(catalog(
            product(10, 53000, false, false, true), product(11, 53000, true, false, false)));
        given(repository.findAllByBrandId(1L)).willReturn(List.of(hidden, closed));

        SyncResult result = service.syncBrand(ACTOR, 1L);

        assertThat(hidden.isSellable()).isFalse();
        assertThat(closed.isSellable()).isFalse();
        assertThat(result.becameUnsellable()).isEqualTo(2);
    }

    @Test
    void 복구되면_다시_판매가능이_되고_노출_설정이_유지되며_복구로_집계된다() {
        BrandSaleSetting s = existing(100, 10, 53000, 70000L, true);
        s.applySnapshot(new OnurimProductSnapshot(10L, 3L, "가게A", "상품10", "MEMORIAL", 1, null, 53000, true, true, true), NOW);
        given(gateway.fetchSnapshot()).willReturn(catalog(product(10, 53000, true, false, true)));
        given(repository.findAllByBrandId(1L)).willReturn(List.of(s));

        SyncResult result = service.syncBrand(ACTOR, 1L);

        assertThat(s.isSellable()).isTrue();
        assertThat(s.isDisplayYn()).isTrue();
        assertThat(result.restored()).isEqualTo(1);
    }

    @Test
    void 가격이_바뀌면_온우림_가격만_갱신되고_판매금액은_유지된다() {
        BrandSaleSetting s = existing(100, 10, 53000, 70000L, true);
        given(gateway.fetchSnapshot()).willReturn(catalog(product(10, 56000, true, false, true)));
        given(repository.findAllByBrandId(1L)).willReturn(List.of(s));

        SyncResult result = service.syncBrand(ACTOR, 1L);

        assertThat(s.getOnurimPrice()).isEqualTo(56000);
        assertThat(s.getSalePrice()).isEqualTo(70000L);
        assertThat(result.updated()).isEqualTo(1);
        assertThat(result.reverseMargin()).isZero();
    }

    @Test
    void 가격이_판매금액_이상으로_오르면_역마진으로_집계된다() {
        BrandSaleSetting s = existing(100, 10, 53000, 70000L, true);
        given(gateway.fetchSnapshot()).willReturn(catalog(product(10, 70000, true, false, true)));
        given(repository.findAllByBrandId(1L)).willReturn(List.of(s));

        assertThat(service.syncBrand(ACTOR, 1L).reverseMargin()).isEqualTo(1);
        assertThat(s.getSalePrice()).isEqualTo(70000L);
    }

    @Test
    void 변경이_없으면_저장하지_않는다() {
        BrandSaleSetting s = existing(100, 10, 53000, null, false);
        given(gateway.fetchSnapshot()).willReturn(catalog(product(10, 53000, true, false, true)));
        given(repository.findAllByBrandId(1L)).willReturn(List.of(s));

        SyncResult result = service.syncBrand(ACTOR, 1L);

        verify(repository, never()).saveAll(any());
        assertThat(result).isEqualTo(new SyncResult(0, 0, 0, 0, 0));
    }

    @Test
    void 카탈로그에_없는_기존_행은_삭제로_처리된다() {
        BrandSaleSetting s = existing(100, 10, 53000, 70000L, true);
        given(gateway.fetchSnapshot()).willReturn(catalog(product(11, 1000, true, false, true)));
        given(repository.findAllByBrandId(1L)).willReturn(List.of(s));

        SyncResult result = service.syncBrand(ACTOR, 1L);

        assertThat(s.isOnurimDeleted()).isTrue();
        assertThat(s.isSellable()).isFalse();
        assertThat(result.becameUnsellable()).isEqualTo(1);
        assertThat(result.created()).isEqualTo(1);
    }

    @Test
    void 수동_새로고침은_브랜드_접근_권한을_확인한다() {
        org.mockito.Mockito.doThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED))
            .when(brandAccess).requireAccess(50L, ShopRole.PARTNER_ADMIN, 7L, 2L);

        assertThatThrownBy(() -> service.syncBrand(ACTOR, 2L)).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.BRAND_ACCESS_DENIED));
        verify(gateway, never()).fetchSnapshot();
    }

    @Test
    void 배치는_카탈로그_조회에_실패하면_아무것도_저장하지_않고_건너뛴다() {
        given(gateway.fetchSnapshot()).willThrow(new ShopBusinessException(ShopErrorCode.SALE_SETTING_CATALOG_UNAVAILABLE));

        SyncSummary summary = service.syncAll();

        assertThat(summary.skipped()).isTrue();
        verify(brandRepository, never()).findAllWithSlug();
        verify(repository, never()).saveAll(anyCollection());
    }

    @Test
    void 수동_새로고침은_카탈로그_조회_실패를_그대로_알린다() {
        given(gateway.fetchSnapshot()).willThrow(new ShopBusinessException(ShopErrorCode.SALE_SETTING_CATALOG_UNAVAILABLE));

        assertThatThrownBy(() -> service.syncBrand(ACTOR, 1L)).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.SALE_SETTING_CATALOG_UNAVAILABLE));
        verify(repository, never()).saveAll(anyCollection());
    }

    @Test
    void 배치는_slug가_있는_브랜드만_대상으로_하고_한_브랜드가_실패해도_계속한다() {
        given(gateway.fetchSnapshot()).willReturn(catalog(product(10, 53000, true, false, true)));
        given(brandRepository.findAllWithSlug()).willReturn(List.of(
            ShopBrand.of(1L, 7L, "A", "brand-a", null), ShopBrand.of(2L, 7L, "B", "brand-b", null)));
        given(repository.findAllByBrandId(1L)).willThrow(new IllegalStateException("db down"));
        given(repository.findAllByBrandId(2L)).willReturn(List.of());

        SyncSummary summary = service.syncAll();

        assertThat(summary.skipped()).isFalse();
        assertThat(summary.brandCount()).isEqualTo(2);
        assertThat(summary.failedBrandCount()).isEqualTo(1);
        verify(repository).saveAll(anyCollection());
    }

    @Test
    void 동기화가_진행_중이면_수동_새로고침은_거부되고_배치는_건너뛴다() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        given(gateway.fetchSnapshot()).willAnswer(inv -> {
            entered.countDown();
            release.await(5, TimeUnit.SECONDS);
            return catalog();
        });
        given(repository.findAllByBrandId(anyLong())).willReturn(List.of());
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<SyncResult> running = pool.submit(() -> service.syncBrand(ACTOR, 1L));
            assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();

            assertThatThrownBy(() -> service.syncBrand(ACTOR, 1L)).isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.SALE_SETTING_SYNC_RUNNING));
            assertThat(service.syncAll().skipped()).isTrue();

            release.countDown();
            running.get(5, TimeUnit.SECONDS);
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }
}
