package com.greenlink.shopcore.application.customer.importing;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.point.service.ShopPointLedger;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.customer.model.CustomerExtras;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment;
import com.greenlink.shopcore.domain.customer.port.CustomerExtrasRepository;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 가져오기 한 묶음을 한 트랜잭션으로 저장한다(#1220): 새 고객 등록 또는 기존 고객 합치기, 추가 정보, 메모,
 * 적립포인트 이관, 감사 로그 1건. 같은 묶음을 다시 보내도 합치기·포인트 중복 방지로 결과가 같다.
 */
@Component
public class CustomerImportWriter {

    public record Counts(int created, int merged, int unchanged, int pointsGranted) {}

    private final ShopCustomerRepository customerRepository;
    private final CustomerExtrasRepository extrasRepository;
    private final ShopPointLedger pointLedger;
    private final AuditRecorder audit;

    public CustomerImportWriter(ShopCustomerRepository customerRepository, CustomerExtrasRepository extrasRepository,
                                ShopPointLedger pointLedger, AuditRecorder audit) {
        this.customerRepository = customerRepository;
        this.extrasRepository = extrasRepository;
        this.pointLedger = pointLedger;
        this.audit = audit;
    }

    @Transactional
    @SuppressWarnings("java:S107")
    public Counts write(Long brandId, Long companyId, List<ImportCustomer> chunk,
                        Map<String, ShopCustomerSegment> segmentMap, Long adminId, String adminName,
                        Long actorCompanyId, int offset, LocalDateTime now) {
        Map<String, ShopCustomer> existing = customerRepository
            .findAllByBrandIdAndPhoneIn(brandId, chunk.stream().map(ImportCustomer::phone).toList()).stream()
            .collect(Collectors.toMap(ShopCustomer::getPhone, Function.identity(), (a, b) -> a));
        Map<Long, CustomerExtras> extras = extrasRepository.findAll(
            existing.values().stream().map(ShopCustomer::getId).toList());
        int created = 0;
        int merged = 0;
        int unchanged = 0;
        int points = 0;
        for (ImportCustomer c : chunk) {
            ShopCustomer found = existing.get(c.phone());
            ShopCustomer saved;
            boolean changed;
            if (found == null) {
                CustomerImportApplier.Result r = CustomerImportApplier.forNew(c,
                    CustomerImportApplier.segmentFor(c, segmentMap));
                saved = customerRepository.register(ShopCustomer.registered(brandId, companyId, c.phone(),
                    CustomerImportApplier.nameFor(c), r.profile(), adminId, adminName, now));
                if (!r.extras().equals(CustomerExtras.EMPTY.normalize())) {
                    extrasRepository.save(brandId, saved.getId(), r.extras().normalize());
                }
                saveMemo(saved, r.memoBlock(), adminId, adminName, now);
                created++;
                changed = true;
            } else {
                CustomerExtras currentExtras = extras.getOrDefault(found.getId(), CustomerExtras.EMPTY);
                CustomerImportApplier.Result r = CustomerImportApplier.forExisting(c, found, currentExtras);
                changed = false;
                if (!r.profile().normalize().equals(found.getProfile())) {
                    List<String> labels = found.updateProfile(found.getName(), r.profile(), adminId, adminName, now);
                    if (!labels.isEmpty()) {
                        customerRepository.saveProfile(found);
                        changed = true;
                    }
                }
                CustomerExtras nextExtras = r.extras().normalize();
                if (!nextExtras.equals(currentExtras)) {
                    extrasRepository.save(brandId, found.getId(), nextExtras);
                    changed = true;
                }
                changed |= saveMemo(found, r.memoBlock(), adminId, adminName, now);
                saved = found;
                if (changed) {
                    merged++;
                } else {
                    unchanged++;
                }
            }
            if (pointLedger.importGrant(saved, c.points(), adminId, adminName, now)) {
                points++;
            }
        }
        audit.record(AuditEntry.of(AuditAction.CUSTOMER_UPDATE, actorCompanyId, brandId, "BRAND", brandId,
            "고객 엑셀 가져오기 " + (offset + 1) + "~" + (offset + chunk.size()) + "번째: 신규 " + created + " · 합침 "
                + merged + " · 변경 없음 " + unchanged + " · 포인트 이관 " + points));
        return new Counts(created, merged, unchanged, points);
    }

    private boolean saveMemo(ShopCustomer customer, String block, Long adminId, String adminName, LocalDateTime now) {
        String next = CustomerImportApplier.appendMemo(customer.getMemo(), block);
        if (Objects.equals(next, customer.getMemo())) {
            return false;
        }
        customer.updateMemo(next, adminId, adminName, now);
        customerRepository.saveMemo(customer);
        return true;
    }
}
