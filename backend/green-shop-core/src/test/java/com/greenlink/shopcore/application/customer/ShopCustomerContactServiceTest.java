package com.greenlink.shopcore.application.customer;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.customer.dto.CustomerContactCommand;
import com.greenlink.shopcore.application.customer.service.ShopCustomerContactService;
import com.greenlink.shopcore.application.customer.service.ShopCustomerContactWriter;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.customer.model.CustomerContact;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerContactRepository;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ShopCustomerContactServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 25, 10, 0);
    private static final ManagementActor BRAND_ADMIN = new ManagementActor(9L, 7L, ShopRole.BRAND_ADMIN);
    private static final CustomerContactCommand CMD = new CustomerContactCommand("김대리", "010-1111-2222", null);

    @Mock ShopCustomerRepository customerRepository;
    @Mock ShopCustomerContactRepository contactRepository;
    @Mock ShopCustomerContactWriter writer;
    @Mock BrandAccessUseCase brandAccess;
    ShopCustomerContactService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(ZoneId.of("Asia/Seoul")).toInstant(), ZoneId.of("Asia/Seoul"));
        service = new ShopCustomerContactService(customerRepository, contactRepository, writer, brandAccess, clock);
    }

    private void customerExists() {
        ShopCustomer c = org.mockito.Mockito.mock(ShopCustomer.class);
        given(customerRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(c));
    }

    @Test
    void 추가하면_writer_로_저장한다() {
        customerExists();
        given(contactRepository.countByCustomer(1L, 5L)).willReturn(3L);
        given(writer.save(any(), eq("추가"))).willAnswer(inv -> inv.getArgument(0));

        CustomerContact saved = service.add(BRAND_ADMIN, 1L, 5L, CMD);

        assertThat(saved.getPhone()).isEqualTo("01011112222");
        assertThat(saved.getCustomerId()).isEqualTo(5L);
        assertThat(saved.getCreatedAt()).isEqualTo(NOW);
        verify(brandAccess).requireAccess(9L, ShopRole.BRAND_ADMIN, 7L, 1L);
    }

    @Test
    void 고객당_50개를_넘으면_거부한다() {
        customerExists();
        given(contactRepository.countByCustomer(1L, 5L)).willReturn(50L);

        assertError(() -> service.add(BRAND_ADMIN, 1L, 5L, CMD), ShopErrorCode.CUSTOMER_CONTACT_LIMIT);
        verify(writer, never()).save(any(), anyString());
    }

    @Test
    void 브랜드_권한이_없으면_아무것도_읽지_않고_거부한다() {
        ShopBusinessException denied = new ShopBusinessException(ShopErrorCode.ACCESS_MANAGE_FORBIDDEN);
        willThrow(denied).given(brandAccess).requireAccess(9L, ShopRole.BRAND_ADMIN, 7L, 2L);

        assertThatThrownBy(() -> service.list(BRAND_ADMIN, 2L, 5L)).isSameAs(denied);
        verifyNoInteractions(customerRepository, contactRepository, writer);
    }

    @Test
    void 다른_브랜드_고객이면_CUSTOMER_NOT_FOUND() {
        given(customerRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.empty());

        assertError(() -> service.add(BRAND_ADMIN, 1L, 5L, CMD), ShopErrorCode.CUSTOMER_NOT_FOUND);
        verifyNoInteractions(writer);
    }

    @Test
    void 다른_고객의_연락처는_수정_삭제할_수_없다() {
        customerExists();
        given(contactRepository.findById(1L, 5L, 99L)).willReturn(Optional.empty());

        assertError(() -> service.update(BRAND_ADMIN, 1L, 5L, 99L, CMD), ShopErrorCode.CUSTOMER_CONTACT_NOT_FOUND);
        assertError(() -> service.delete(BRAND_ADMIN, 1L, 5L, 99L), ShopErrorCode.CUSTOMER_CONTACT_NOT_FOUND);
        verifyNoInteractions(writer);
    }

    @Test
    void 바뀐_게_없으면_저장하지_않고_바뀌면_수정으로_저장한다() {
        customerExists();
        CustomerContact existing = CustomerContact.restore(3L, 1L, 5L, "김대리", "01011112222", null, NOW, NOW);
        given(contactRepository.findById(1L, 5L, 3L)).willReturn(Optional.of(existing));

        service.update(BRAND_ADMIN, 1L, 5L, 3L, CMD);
        verify(writer, never()).save(any(), anyString());

        given(writer.save(any(), eq("수정"))).willAnswer(inv -> inv.getArgument(0));
        CustomerContact updated = service.update(BRAND_ADMIN, 1L, 5L, 3L,
            new CustomerContactCommand("김과장", "01011112222", "총무"));
        assertThat(updated.getName()).isEqualTo("김과장");
    }

    @Test
    void 삭제는_writer_로() {
        customerExists();
        CustomerContact existing = CustomerContact.restore(3L, 1L, 5L, "김대리", "01011112222", null, NOW, NOW);
        given(contactRepository.findById(1L, 5L, 3L)).willReturn(Optional.of(existing));

        service.delete(BRAND_ADMIN, 1L, 5L, 3L);

        verify(writer).delete(existing);
    }

    @Test
    void 잘못된_입력은_개수를_세기_전에_거부한다() {
        customerExists();
        assertError(() -> service.add(BRAND_ADMIN, 1L, 5L, new CustomerContactCommand("", "0101111", null)),
            ShopErrorCode.CUSTOMER_CONTACT_INVALID);
        verify(contactRepository, never()).countByCustomer(any(), any());
    }

    private static void assertError(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ShopErrorCode code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }
}
