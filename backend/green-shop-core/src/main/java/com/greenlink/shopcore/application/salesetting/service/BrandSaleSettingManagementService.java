package com.greenlink.shopcore.application.salesetting.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.salesetting.dto.BulkMarginCommand;
import com.greenlink.shopcore.application.salesetting.dto.BulkMarginPreview;
import com.greenlink.shopcore.application.salesetting.dto.SaleSettingFilter;
import com.greenlink.shopcore.application.salesetting.dto.SaleSettingPage;
import com.greenlink.shopcore.application.salesetting.dto.VendorOption;
import com.greenlink.shopcore.application.salesetting.usecase.BrandSaleSettingManagementUseCase;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@Transactional
public class BrandSaleSettingManagementService implements BrandSaleSettingManagementUseCase {

    private static final BigDecimal MAX_PERCENT = BigDecimal.valueOf(1000);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final long MAX_SALE_PRICE = 1_000_000_000L;

    private static final Comparator<BrandSaleSetting> LIST_ORDER = Comparator
        .comparing((BrandSaleSetting s) -> s.getVendorName() == null ? "" : s.getVendorName())
        .thenComparingInt(BrandSaleSetting::getSortOrder)
        .thenComparing(BrandSaleSetting::getId);

    private final BrandSaleSettingRepository repository;
    private final BrandAccessUseCase brandAccess;
    private final AuditRecorder audit;

    public BrandSaleSettingManagementService(BrandSaleSettingRepository repository, BrandAccessUseCase brandAccess,
                                             AuditRecorder audit) {
        this.audit = audit;
        this.repository = repository;
        this.brandAccess = brandAccess;
    }

    @Override
    @Transactional(readOnly = true)
    public SaleSettingPage list(ManagementActor actor, Long brandId, SaleSettingFilter filter) {
        requireAccess(actor, brandId);
        String keyword = filter.keyword() == null ? "" : filter.keyword().trim().toLowerCase(Locale.ROOT);
        List<BrandSaleSetting> matched = repository.findAllByBrandId(brandId).stream()
            .filter(s -> filter.vendorCompanyId() == null || filter.vendorCompanyId().equals(s.getVendorCompanyId()))
            .filter(s -> keyword.isEmpty() || s.getName().toLowerCase(Locale.ROOT).contains(keyword))
            .filter(s -> matches(s, filter.status()))
            .sorted(LIST_ORDER)
            .toList();
        int from = (int) Math.min((long) filter.page() * filter.size(), matched.size());
        int to = Math.min(from + filter.size(), matched.size());
        return new SaleSettingPage(matched.subList(from, to), matched.size(), filter.page(), filter.size());
    }

    @Override
    @Transactional(readOnly = true)
    public List<VendorOption> listVendors(ManagementActor actor, Long brandId) {
        requireAccess(actor, brandId);
        Map<Long, VendorOption> vendors = new LinkedHashMap<>();
        repository.findAllByBrandId(brandId).stream().sorted(LIST_ORDER)
            .forEach(s -> vendors.putIfAbsent(s.getVendorCompanyId(),
                new VendorOption(s.getVendorCompanyId(), s.getVendorName())));
        return List.copyOf(vendors.values());
    }

    @Override
    public BrandSaleSetting updateSale(ManagementActor actor, Long brandId, Long saleSettingId,
                                       Long salePrice, boolean displayYn) {
        requireAccess(actor, brandId);
        BrandSaleSetting setting = repository.findByIdAndBrandId(saleSettingId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.SALE_SETTING_NOT_FOUND));
        String before = price(setting.getSalePrice()) + (setting.isDisplayYn() ? "" : "(숨김)");
        setting.changeSale(salePrice, displayYn);
        BrandSaleSetting saved = repository.save(setting);
        String after = price(salePrice) + (displayYn ? "" : "(숨김)");
        if (!before.equals(after)) {
            audit.record(AuditEntry.of(AuditAction.SALE_PRICE_UPDATE, null, brandId, "SALE_SETTING", saleSettingId,
                setting.getName() + " · " + before + " → " + after));
        }
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public BulkMarginPreview previewBulkMargin(ManagementActor actor, Long brandId, BulkMarginCommand command) {
        requireAccess(actor, brandId);
        return buildPreview(brandId, command).preview();
    }

    @Override
    public int applyBulkMargin(ManagementActor actor, Long brandId, BulkMarginCommand command) {
        requireAccess(actor, brandId);
        BulkPlan plan = buildPreview(brandId, command);
        for (BrandSaleSetting setting : plan.targets()) {
            setting.changeSale(plan.newPrices().get(setting.getId()), setting.isDisplayYn());
        }
        if (!plan.targets().isEmpty()) {
            repository.saveAll(plan.targets());
            audit.record(AuditEntry.of(AuditAction.SALE_PRICE_BULK, null, brandId, "SALE_SETTING", null,
                plan.targets().size() + "개 · " + (command.mode() == BulkMarginCommand.Mode.PERCENT
                    ? "원가 +" + command.value().stripTrailingZeros().toPlainString() + "%"
                    : "원가 +" + price(command.value().longValue()))
                    + (command.vendorCompanyId() != null ? " · 수주사 " + command.vendorCompanyId() : "")
                    + (command.overwriteExisting() ? " · 기존 판매가 덮어씀" : "")));
        }
        return plan.targets().size();
    }

    private static String price(Long value) {
        return value == null ? "미설정" : String.format("%,d원", value);
    }

    private BulkPlan buildPreview(Long brandId, BulkMarginCommand command) {
        validate(command);
        List<BrandSaleSetting> candidates = command.vendorCompanyId() != null
            ? repository.findAllByBrandId(brandId).stream()
                .filter(s -> command.vendorCompanyId().equals(s.getVendorCompanyId())).toList()
            : loadSelected(brandId, command.saleSettingIds());

        List<BrandSaleSetting> targets = candidates.stream()
            .filter(s -> !s.isOnurimDeleted())
            .filter(s -> command.overwriteExisting() || s.getSalePrice() == null)
            .sorted(LIST_ORDER)
            .toList();

        Map<Long, Long> newPrices = new LinkedHashMap<>();
        List<BulkMarginPreview.Item> items = new ArrayList<>();
        for (BrandSaleSetting s : targets) {
            long newPrice = computePrice(s.getOnurimPrice(), command);
            if (newPrice > MAX_SALE_PRICE) {
                throw new ShopBusinessException(ShopErrorCode.SALE_SETTING_BULK_INVALID);
            }
            newPrices.put(s.getId(), newPrice);
            items.add(new BulkMarginPreview.Item(s.getId(), s.getName(), s.getOnurimPrice(), s.getSalePrice(), newPrice));
        }
        return new BulkPlan(targets, newPrices,
            new BulkMarginPreview(items, targets.size(), candidates.size() - targets.size()));
    }

    private List<BrandSaleSetting> loadSelected(Long brandId, List<Long> ids) {
        List<Long> distinct = ids.stream().distinct().toList();
        List<BrandSaleSetting> found = repository.findAllByIdInAndBrandId(distinct, brandId);
        if (found.size() != distinct.size()
            || !new HashSet<>(distinct).equals(new HashSet<>(found.stream().map(BrandSaleSetting::getId).toList()))) {
            throw new ShopBusinessException(ShopErrorCode.SALE_SETTING_NOT_FOUND);
        }
        return found;
    }

    private void validate(BulkMarginCommand command) {
        boolean byVendor = command.vendorCompanyId() != null;
        boolean byIds = command.saleSettingIds() != null && !command.saleSettingIds().isEmpty();
        if (byVendor == byIds || command.mode() == null || command.value() == null
            || command.value().signum() <= 0
            || command.value().compareTo(BigDecimal.valueOf(MAX_SALE_PRICE)) > 0
            || (command.mode() == BulkMarginCommand.Mode.PERCENT && command.value().compareTo(MAX_PERCENT) > 0)) {
            throw new ShopBusinessException(ShopErrorCode.SALE_SETTING_BULK_INVALID);
        }
    }

    /** PERCENT는 100원 단위로 올림, FIXED는 원 단위 가산. 결과는 항상 온우림 가격보다 크다. */
    static long computePrice(long onurimPrice, BulkMarginCommand command) {
        if (command.mode() == BulkMarginCommand.Mode.FIXED) {
            return onurimPrice + command.value().setScale(0, RoundingMode.CEILING).longValueExact();
        }
        BigDecimal raw = BigDecimal.valueOf(onurimPrice)
            .multiply(HUNDRED.add(command.value()))
            .divide(HUNDRED);
        return raw.divide(HUNDRED, 0, RoundingMode.CEILING).multiply(HUNDRED).longValueExact();
    }

    private static boolean matches(BrandSaleSetting s, SaleSettingFilter.Status status) {
        return switch (status) {
            case ALL -> true;
            case SELLABLE -> s.isSellable();
            case UNSELLABLE -> !s.isSellable();
            case NO_SALE_PRICE -> s.getSalePrice() == null;
            case REVERSE_MARGIN -> s.isReverseMargin();
            case DISPLAYED -> s.isDisplayYn();
        };
    }

    private void requireAccess(ManagementActor actor, Long brandId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
    }

    private record BulkPlan(List<BrandSaleSetting> targets, Map<Long, Long> newPrices, BulkMarginPreview preview) {}
}
