package com.greenlink.shopcore.application.customer.importing;

import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.point.service.ShopPointLedger;
import com.greenlink.shopcore.domain.customer.model.CustomerExtras;
import com.greenlink.shopcore.domain.customer.model.CustomerProfile;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerType;
import com.greenlink.shopcore.domain.customer.port.CustomerExtrasRepository;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.point.model.PointTransaction;
import com.greenlink.shopcore.domain.point.port.ShopPointRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CustomerImportWriterTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 31, 10, 0);

    @Mock ShopCustomerRepository customerRepository;
    @Mock CustomerExtrasRepository extrasRepository;
    @Mock ShopPointLedger pointLedger;
    @Mock AuditRecorder audit;

    private ImportCustomer customer(String phone, long points, String note) {
        CustomerImportNormalizer n = new CustomerImportNormalizer(2026);
        Map<ImportField, String> m = note == null
            ? Map.of(ImportField.MOBILE, phone, ImportField.CEO_NAME, "홍길동", ImportField.GROUP_CODE, "A")
            : Map.of(ImportField.MOBILE, phone, ImportField.CEO_NAME, "홍길동", ImportField.NOTE, note);
        return CustomerImportMerger.merge(List.of(n.normalize(new RawImportRow(2, m, List.of("보내는이")))))
            .getFirst().withPoints(points);
    }

    @Test
    void 새_고객을_등록하고_추가정보와_포인트를_넣는다() {
        CustomerImportWriter writer = new CustomerImportWriter(customerRepository, extrasRepository, pointLedger, audit);
        given(customerRepository.findAllByBrandIdAndPhoneIn(eq(1L), any())).willReturn(List.of());
        given(extrasRepository.findAll(any())).willReturn(Map.of());
        given(customerRepository.register(any())).willAnswer(inv -> {
            ShopCustomer c = inv.getArgument(0);
            return ShopCustomer.restore(55L, 1L, 7L, c.getPhone(), c.getName(), ShopCustomerType.GUEST, null, null,
                null, null, NOW, null).withProfile(c.getProfile(), 9L, "직원", NOW);
        });
        given(pointLedger.importGrant(any(), eq(1200L), eq(9L), eq("직원"), eq(NOW))).willReturn(true);

        CustomerImportWriter.Counts counts = writer.write(1L, 7L, List.of(customer("01011112222", 1200, null)),
            Map.of(), 9L, "직원", 7L, 0, NOW);

        assertThat(counts.created()).isEqualTo(1);
        assertThat(counts.pointsGranted()).isEqualTo(1);
        ArgumentCaptor<CustomerExtras> extras = ArgumentCaptor.forClass(CustomerExtras.class);
        verify(extrasRepository).save(eq(1L), eq(55L), extras.capture());
        assertThat(extras.getValue().groupCode()).isEqualTo("A");
        assertThat(extras.getValue().senderNames()).containsExactly("보내는이");
        verify(audit).record(any());
    }

    @Test
    void 이미_합쳐진_고객을_다시_보내면_변경_없음() {
        CustomerImportWriter writer = new CustomerImportWriter(customerRepository, extrasRepository, pointLedger, audit);
        ShopCustomer existing = ShopCustomer.restore(55L, 1L, 7L, "01011112222", "홍길동", ShopCustomerType.GUEST,
            "[엑셀 이관]\n단골", null, null, null, NOW, null)
            .withProfile(new CustomerProfile(ShopCustomerSegment.PERSONAL, null, null, null, null, null, null, null,
                null, null, null, null, null), null, null, null);
        CustomerExtras extras = new CustomerExtras(null, null, "홍길동", null, null, null, null, null, null, null,
            null, null, null, null, null, null, List.of("보내는이"));
        given(customerRepository.findAllByBrandIdAndPhoneIn(eq(1L), any())).willReturn(List.of(existing));
        given(extrasRepository.findAll(any())).willReturn(Map.of(55L, extras));

        CustomerImportWriter.Counts counts = writer.write(1L, 7L, List.of(customer("01011112222", 0, "단골")),
            Map.of(), 9L, "직원", 7L, 0, NOW);

        assertThat(counts.unchanged()).isEqualTo(1);
        verify(customerRepository, never()).register(any());
        verify(customerRepository, never()).saveMemo(any());
        verify(extrasRepository, never()).save(anyLong(), anyLong(), any());
    }

    @Test
    void 포인트_이관은_번호당_한_번() {
        ShopPointRepository points = org.mockito.Mockito.mock(ShopPointRepository.class);
        ShopPointLedger ledger = new ShopPointLedger(points, customerRepository, audit);
        ShopCustomer c = ShopCustomer.restore(55L, 1L, 7L, "01011112222", "홍길동", ShopCustomerType.GUEST, null, null,
            null, null, NOW, null);
        given(points.existsDedupKey("IMPORT:1:01011112222")).willReturn(false, true);
        given(points.increase(55L, 300L)).willReturn(300L);

        assertThat(ledger.importGrant(c, 300, 9L, "직원", NOW)).isTrue();
        assertThat(ledger.importGrant(c, 300, 9L, "직원", NOW)).isFalse();
        ArgumentCaptor<PointTransaction> tx = ArgumentCaptor.forClass(PointTransaction.class);
        verify(points).append(tx.capture());
        assertThat(tx.getValue().dedupKey()).isEqualTo("IMPORT:1:01011112222");
        assertThat(tx.getValue().amount()).isEqualTo(300);
    }
}
