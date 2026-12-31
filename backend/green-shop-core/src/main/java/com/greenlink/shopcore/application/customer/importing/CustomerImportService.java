package com.greenlink.shopcore.application.customer.importing;

import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.customer.model.CustomerExtras;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment;
import com.greenlink.shopcore.domain.customer.port.CustomerExtrasRepository;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 고객 엑셀 가져오기(#1220). 트랜잭션 없음: 읽기·정리·관리자 이름(온우림 호출)을 먼저 끝내고,
 * 저장은 묶음마다 {@link CustomerImportWriter} 한 트랜잭션으로(#1053 — 다른 빈이라 프록시를 거친다).
 */
@Service
public class CustomerImportService implements CustomerImportUseCase {

    private static final Logger log = LoggerFactory.getLogger(CustomerImportService.class);
    static final int MAX_ROWS = 20_000;
    static final int LIST_LIMIT = 300;
    static final int CHUNK_MAX = 500;
    private static final Pattern BUSINESS_WORDS = Pattern.compile("기업|법인|회사|업체|거래처|사업|단체|관공서|화원|꽃집");

    private final BrandAccessUseCase brandAccess;
    private final ShopBrandRepository brandRepository;
    private final ShopCustomerRepository customerRepository;
    private final CustomerExtrasRepository extrasRepository;
    private final CustomerImportStore store;
    private final CustomerImportWriter writer;
    private final IdentityVerifier identityVerifier;
    private final Clock clock;

    @SuppressWarnings("java:S107")
    public CustomerImportService(BrandAccessUseCase brandAccess, ShopBrandRepository brandRepository,
                                 ShopCustomerRepository customerRepository, CustomerExtrasRepository extrasRepository,
                                 CustomerImportStore store, CustomerImportWriter writer,
                                 IdentityVerifier identityVerifier, Clock clock) {
        this.brandAccess = brandAccess;
        this.brandRepository = brandRepository;
        this.customerRepository = customerRepository;
        this.extrasRepository = extrasRepository;
        this.store = store;
        this.writer = writer;
        this.identityVerifier = identityVerifier;
        this.clock = clock;
    }

    @Override
    public CustomerImportPreview preview(ManagementActor actor, Long brandId, List<RawImportRow> rows) {
        requireImporter(actor, brandId);
        if (rows.size() > MAX_ROWS) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_IMPORT_TOO_MANY);
        }
        CustomerImportNormalizer normalizer = new CustomerImportNormalizer(LocalDate.now(clock).getYear());
        List<ImportRow> normalized = rows.stream().map(normalizer::normalize).toList();
        List<CustomerImportPreview.RowIssue> errors = new ArrayList<>();
        for (ImportRow r : normalized) {
            if (r.error() != null) {
                errors.add(new CustomerImportPreview.RowIssue(r.rowNo(), r.error()));
            }
        }
        List<ImportCustomer> customers = CustomerImportMerger.merge(normalized);
        Map<String, ShopCustomer> existing = existingByPhone(brandId, customers);
        Map<Long, CustomerExtras> extras = extrasRepository.findAll(
            existing.values().stream().map(ShopCustomer::getId).toList());

        List<CustomerImportPreview.MergeView> merges = new ArrayList<>();
        List<CustomerImportPreview.RowIssue> warnings = new ArrayList<>();
        int existingCount = 0;
        int mergedRows = 0;
        int warningCount = 0;
        long points = 0;
        Map<String, Integer> segmentCounts = new LinkedHashMap<>();
        for (ImportCustomer c : customers) {
            points += c.points();
            if (c.rows().size() > 1) {
                mergedRows += c.rows().size() - 1;
            }
            if (c.rawSegment() != null) {
                segmentCounts.merge(c.rawSegment(), 1, Integer::sum);
            }
            warningCount += c.warnings().size();
            for (String w : c.warnings()) {
                if (warnings.size() < LIST_LIMIT) {
                    warnings.add(new CustomerImportPreview.RowIssue(c.firstRow(), w));
                }
            }
            ShopCustomer found = existing.get(c.phone());
            List<FieldChange> changes = new ArrayList<>(c.changes());
            if (found != null) {
                existingCount++;
                changes.addAll(CustomerImportApplier.forExisting(c, found,
                    extras.getOrDefault(found.getId(), CustomerExtras.EMPTY)).changes());
            }
            if ((found != null || c.rows().size() > 1) && merges.size() < LIST_LIMIT) {
                merges.add(new CustomerImportPreview.MergeView(c.phone(),
                    found != null ? found.getName() : CustomerImportApplier.nameFor(c), c.rows(),
                    found == null ? null : found.getId(), changes));
            }
        }
        CustomerImportStore.Session session = store.put(brandId, actor.adminId(), customers);
        List<CustomerImportPreview.SegmentValue> segments = segmentCounts.entrySet().stream()
            .map(e -> new CustomerImportPreview.SegmentValue(e.getKey(), e.getValue(), suggest(e.getKey())))
            .toList();
        log.info("shop.customer.import.preview brandId={} rows={} customers={} existing={} errors={}", brandId,
            rows.size(), customers.size(), existingCount, errors.size());
        return new CustomerImportPreview(session.token(), rows.size(), customers.size(),
            customers.size() - existingCount, existingCount, mergedRows, errors.size(), warningCount, points,
            segments, errors.size() > LIST_LIMIT ? errors.subList(0, LIST_LIMIT) : errors, warnings, merges);
    }

    @Override
    public CustomerImportChunkResult commit(ManagementActor actor, Long brandId, String token,
                                            Map<String, ShopCustomerSegment> segmentMap, int offset, int limit) {
        requireImporter(actor, brandId);
        CustomerImportStore.Session session = store.get(token, brandId, actor.adminId())
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_IMPORT_EXPIRED));
        List<ImportCustomer> all = session.customers();
        int from = Math.clamp(offset, 0, all.size());
        int to = Math.min(all.size(), from + Math.clamp(limit, 1, CHUNK_MAX));
        if (from >= to) {
            return new CustomerImportChunkResult(from, 0, 0, 0, 0, 0, to, all.size());
        }
        ShopBrand brand = brandRepository.findById(brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));
        String adminName = adminName(actor.adminId());
        CustomerImportWriter.Counts counts = writer.write(brandId, brand.getCompanyId(), all.subList(from, to),
            segmentMap == null ? Map.of() : segmentMap, actor.adminId(), adminName, actor.companyId(), from,
            LocalDateTime.now(clock));
        return new CustomerImportChunkResult(from, to - from, counts.created(), counts.merged(), counts.unchanged(),
            counts.pointsGranted(), to, all.size());
    }

    static ShopCustomerSegment suggest(String raw) {
        return BUSINESS_WORDS.matcher(raw).find() ? ShopCustomerSegment.BUSINESS : ShopCustomerSegment.PERSONAL;
    }

    private Map<String, ShopCustomer> existingByPhone(Long brandId, List<ImportCustomer> customers) {
        List<String> phones = customers.stream().map(ImportCustomer::phone).toList();
        return customerRepository.findAllByBrandIdAndPhoneIn(brandId, phones).stream()
            .collect(Collectors.toMap(ShopCustomer::getPhone, Function.identity(), (a, b) -> a));
    }

    private void requireImporter(ManagementActor actor, Long brandId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        if (actor.role() != ShopRole.SUPER_ADMIN && actor.role() != ShopRole.PARTNER_ADMIN) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_IMPORT_FORBIDDEN);
        }
    }

    private String adminName(Long adminId) {
        try {
            return identityVerifier.getAccount(adminId).name();
        } catch (RuntimeException e) {
            log.warn("가져오기 처리자 이름 조회 실패, 이름 없이 저장합니다: {}", e.getMessage());
            return null;
        }
    }
}
