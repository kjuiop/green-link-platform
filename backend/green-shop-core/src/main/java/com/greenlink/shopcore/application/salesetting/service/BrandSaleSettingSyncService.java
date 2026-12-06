package com.greenlink.shopcore.application.salesetting.service;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.salesetting.dto.CatalogSnapshot;
import com.greenlink.shopcore.application.salesetting.dto.SyncResult;
import com.greenlink.shopcore.application.salesetting.dto.SyncSummary;
import com.greenlink.shopcore.application.salesetting.port.OnurimCatalogGateway;
import com.greenlink.shopcore.application.salesetting.usecase.BrandSaleSettingSyncUseCase;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.model.OnurimProductSnapshot;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.domain.vendorregion.model.RegionNames;
import com.greenlink.shopcore.domain.vendorregion.model.VendorRegion;
import com.greenlink.shopcore.domain.vendorregion.port.VendorRegionRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class BrandSaleSettingSyncService implements BrandSaleSettingSyncUseCase {

    private static final Logger log = LoggerFactory.getLogger(BrandSaleSettingSyncService.class);

    private final ShopBrandRepository brandRepository;
    private final BrandSaleSettingRepository repository;
    private final OnurimCatalogGateway gateway;
    private final VendorRegionRepository regionRepository;
    private final BrandAccessUseCase brandAccess;
    private final TransactionOperations tx;
    private final Clock clock;
    private final ReentrantLock lock = new ReentrantLock();

    public BrandSaleSettingSyncService(ShopBrandRepository brandRepository,
                                       BrandSaleSettingRepository repository,
                                       OnurimCatalogGateway gateway,
                                       VendorRegionRepository regionRepository,
                                       BrandAccessUseCase brandAccess,
                                       TransactionOperations tx,
                                       Clock clock) {
        this.brandRepository = brandRepository;
        this.repository = repository;
        this.gateway = gateway;
        this.regionRepository = regionRepository;
        this.brandAccess = brandAccess;
        this.tx = tx;
        this.clock = clock;
    }

    @Override
    public SyncSummary syncAll() {
        if (!lock.tryLock()) {
            log.info("온우림 상품 동기화가 이미 진행 중이라 이번 회차는 건너뜁니다.");
            return SyncSummary.skippedRun();
        }
        try {
            CatalogSnapshot snapshot;
            try {
                snapshot = gateway.fetchSnapshot();
            } catch (RuntimeException e) {
                log.warn("온우림 카탈로그를 읽지 못해 이번 동기화를 건너뜁니다: {}", e.getMessage());
                return SyncSummary.skippedRun();
            }
            saveRegions(snapshot);
            List<ShopBrand> brands = brandRepository.findAllWithSlug();
            int failed = 0;
            for (ShopBrand brand : brands) {
                try {
                    syncInTransaction(brand.getId(), snapshot);
                } catch (RuntimeException e) {
                    failed++;
                    log.error("브랜드 {} 온우림 상품 동기화에 실패했습니다.", brand.getId(), e);
                }
            }
            return new SyncSummary(false, brands.size(), failed);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public SyncResult syncBrand(ManagementActor actor, Long brandId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        if (!lock.tryLock()) {
            throw new ShopBusinessException(ShopErrorCode.SALE_SETTING_SYNC_RUNNING);
        }
        try {
            CatalogSnapshot snapshot = gateway.fetchSnapshot();
            saveRegions(snapshot);
            return syncInTransaction(brandId, snapshot);
        } finally {
            lock.unlock();
        }
    }

    /** 꽃집 배송 지역을 약칭으로 맞춰 통째로 바꾼다. 실패해도 상품 동기화는 계속한다. */
    private void saveRegions(CatalogSnapshot snapshot) {
        Set<VendorRegion> regions = new LinkedHashSet<>();
        for (CatalogSnapshot.Vendor v : snapshot.vendors()) {
            for (CatalogSnapshot.Region r : v.regions()) {
                VendorRegion region = RegionNames.normalize(v.companyId(), r.sido(), r.sigungu());
                if (region != null) {
                    regions.add(region);
                }
            }
        }
        try {
            regionRepository.replaceAll(List.copyOf(regions));
        } catch (RuntimeException e) {
            log.error("꽃집 배송 지역 저장에 실패했습니다. 상품 동기화는 계속합니다.", e);
        }
    }

    private SyncResult syncInTransaction(Long brandId, CatalogSnapshot snapshot) {
        return Objects.requireNonNull(tx.execute(status -> syncOne(brandId, snapshot)));
    }

    private SyncResult syncOne(Long brandId, CatalogSnapshot catalog) {
        LocalDateTime now = LocalDateTime.now(clock);
        Map<Long, String> vendorNames = new HashMap<>();
        catalog.vendors().forEach(v -> vendorNames.put(v.companyId(), v.name()));

        Map<Long, BrandSaleSetting> existing = new HashMap<>();
        List<BrandSaleSetting> all = new ArrayList<>(repository.findAllByBrandId(brandId));
        all.forEach(s -> existing.put(s.getOnurimProductId(), s));

        List<BrandSaleSetting> toSave = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        int created = 0;
        int updated = 0;
        int becameUnsellable = 0;
        int restored = 0;

        for (CatalogSnapshot.Product p : catalog.products()) {
            seen.add(p.productId());
            OnurimProductSnapshot snapshot = toSnapshot(p, vendorNames);
            BrandSaleSetting current = existing.get(p.productId());
            if (current == null) {
                if (p.deleted()) {
                    continue;
                }
                BrandSaleSetting fresh = BrandSaleSetting.create(brandId, snapshot, now);
                toSave.add(fresh);
                all.add(fresh);
                created++;
                continue;
            }
            boolean wasSellable = current.isSellable();
            if (current.applySnapshot(snapshot, now)) {
                toSave.add(current);
                updated++;
                if (wasSellable && !current.isSellable()) {
                    becameUnsellable++;
                } else if (!wasSellable && current.isSellable()) {
                    restored++;
                }
            }
        }

        for (BrandSaleSetting current : existing.values()) {
            if (seen.contains(current.getOnurimProductId())) {
                continue;
            }
            boolean wasSellable = current.isSellable();
            if (current.markMissing(now)) {
                toSave.add(current);
                if (wasSellable) {
                    becameUnsellable++;
                }
            }
        }

        if (!toSave.isEmpty()) {
            repository.saveAll(toSave);
        }
        int reverseMargin = (int) all.stream().filter(BrandSaleSetting::isReverseMargin).count();
        return new SyncResult(created, updated, becameUnsellable, restored, reverseMargin);
    }

    private OnurimProductSnapshot toSnapshot(CatalogSnapshot.Product p, Map<Long, String> vendorNames) {
        return new OnurimProductSnapshot(p.productId(), p.vendorCompanyId(),
            vendorNames.getOrDefault(p.vendorCompanyId(), ""), p.name(), p.category(), p.sortOrder(),
            p.memo(), p.price(), p.enabled(), p.deleted(), p.vendorAvailable());
    }
}
