package com.greenlink.shopcore.application.customer;

import com.greenlink.shopcore.application.auth.dto.VerifiedIdentity;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.customer.dto.CustomerDetailView;
import com.greenlink.shopcore.application.customer.dto.CustomerListView;
import com.greenlink.shopcore.application.customer.service.ShopCustomerManagementService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.customer.model.CustomerOrderStats;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerPage;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerType;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ShopCustomerManagementServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 10, 0);
    private static final ManagementActor BRAND_ADMIN = new ManagementActor(9L, 7L, ShopRole.BRAND_ADMIN);

    @Mock com.greenlink.shopcore.application.audit.service.AuditRecorder audit;
    @Mock ShopCustomerRepository customerRepository;
    @Mock ShopOrderRepository orderRepository;
    @Mock BrandAccessUseCase brandAccess;
    @Mock IdentityVerifier identityVerifier;

    ShopCustomerManagementService service;

    @BeforeEach
    void setUp() {
        service = new ShopCustomerManagementService(customerRepository, orderRepository, brandAccess, identityVerifier,
            Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE), audit);
    }

    private static ShopCustomer customer(long id, String memo) {
        return ShopCustomer.restore(id, 1L, 7L, "01012345678", "홍길동", ShopCustomerType.GUEST, memo, null, null,
            null, NOW.minusDays(3), NOW.minusDays(1));
    }

    @Test
    void 목록은_결제_완료_이후_주문으로_계산한_주문_수와_합계를_붙이고_주문이_없으면_0이다() {
        given(customerRepository.search(1L, "1234", ShopCustomerType.GUEST, 0, 20))
            .willReturn(new ShopCustomerPage(List.of(customer(55L, null), customer(56L, null)), 2, 0, 20));
        given(orderRepository.statsByCustomer(List.of(55L, 56L), ShopOrderStatus.PAID_STATUSES))
            .willReturn(Map.of(55L, new CustomerOrderStats(2, 140000)));

        CustomerListView view = service.list(BRAND_ADMIN, 1L, "1234", ShopCustomerType.GUEST, 0, 20);

        assertThat(view.items()).hasSize(2);
        assertThat(view.items().get(0).stats()).isEqualTo(new CustomerOrderStats(2, 140000));
        assertThat(view.items().get(1).stats()).isEqualTo(CustomerOrderStats.EMPTY);
        verify(brandAccess).requireAccess(9L, ShopRole.BRAND_ADMIN, 7L, 1L);
    }

    @Test
    void 목록_크기는_1에서_100으로_맞춘다() {
        given(customerRepository.search(1L, null, null, 0, 100)).willReturn(new ShopCustomerPage(List.of(), 0, 0, 100));

        service.list(BRAND_ADMIN, 1L, null, null, -1, 500);

        verify(orderRepository, never()).statsByCustomer(any(), any());
    }

    @Test
    void 브랜드_권한이_없으면_목록_상세_메모_모두_거부한다() {
        ShopBusinessException denied = new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED);
        willThrow(denied).given(brandAccess).requireAccess(9L, ShopRole.BRAND_ADMIN, 7L, 2L);

        assertThatThrownBy(() -> service.list(BRAND_ADMIN, 2L, null, null, 0, 20)).isSameAs(denied);
        assertThatThrownBy(() -> service.get(BRAND_ADMIN, 2L, 55L)).isSameAs(denied);
        assertThatThrownBy(() -> service.updateMemo(BRAND_ADMIN, 2L, 55L, "메모")).isSameAs(denied);
        verify(customerRepository, never()).findByIdAndBrandId(anyLong(), anyLong());
        verify(customerRepository, never()).saveMemo(any());
    }

    @Test
    void 다른_브랜드_고객_번호로는_찾을_수_없다() {
        given(customerRepository.findByIdAndBrandId(55L, 1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(BRAND_ADMIN, 1L, 55L))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.CUSTOMER_NOT_FOUND));
    }

    @Test
    void 상세는_결제_합계와_최근_주문_20건을_함께_준다() {
        given(customerRepository.findByIdAndBrandId(55L, 1L)).willReturn(Optional.of(customer(55L, "전화 선호")));
        given(orderRepository.statsByCustomer(List.of(55L), ShopOrderStatus.PAID_STATUSES))
            .willReturn(Map.of(55L, new CustomerOrderStats(1, 70000)));
        given(orderRepository.findRecentByCustomer(1L, 55L, 20)).willReturn(List.of());

        CustomerDetailView view = service.get(BRAND_ADMIN, 1L, 55L);

        assertThat(view.customer().getMemo()).isEqualTo("전화 선호");
        assertThat(view.stats().paidAmount()).isEqualTo(70000);
    }

    @Test
    void 메모를_저장하면_수정자_이름과_시각을_남긴다() {
        given(customerRepository.findByIdAndBrandId(55L, 1L)).willReturn(Optional.of(customer(55L, null)));
        given(identityVerifier.getAccount(9L))
            .willReturn(new VerifiedIdentity(9L, "brand01", "김관리", 7L, "AI flower", true, true, true, false));
        given(customerRepository.saveMemo(any())).willAnswer(i -> i.getArgument(0));
        given(orderRepository.statsByCustomer(List.of(55L), ShopOrderStatus.PAID_STATUSES)).willReturn(Map.of());
        given(orderRepository.findRecentByCustomer(1L, 55L, 20)).willReturn(List.of());

        CustomerDetailView view = service.updateMemo(BRAND_ADMIN, 1L, 55L, " 까다로움, 리본 확인 필수 ");

        assertThat(view.customer().getMemo()).isEqualTo("까다로움, 리본 확인 필수");
        assertThat(view.customer().getMemoUpdatedByName()).isEqualTo("김관리");
        assertThat(view.customer().getMemoUpdatedAt()).isEqualTo(NOW);
        assertThat(view.stats()).isEqualTo(CustomerOrderStats.EMPTY);
    }

    @Test
    void 수정자_이름을_못_가져와도_메모는_저장한다() {
        given(customerRepository.findByIdAndBrandId(55L, 1L)).willReturn(Optional.of(customer(55L, null)));
        given(identityVerifier.getAccount(9L)).willThrow(new IllegalStateException("onurim down"));
        given(customerRepository.saveMemo(any())).willAnswer(i -> i.getArgument(0));
        given(orderRepository.statsByCustomer(List.of(55L), ShopOrderStatus.PAID_STATUSES)).willReturn(Map.of());
        given(orderRepository.findRecentByCustomer(1L, 55L, 20)).willReturn(List.of());

        CustomerDetailView view = service.updateMemo(BRAND_ADMIN, 1L, 55L, "메모");

        assertThat(view.customer().getMemo()).isEqualTo("메모");
        assertThat(view.customer().getMemoUpdatedByName()).isNull();
        assertThat(view.customer().getMemoUpdatedBy()).isEqualTo(9L);
    }
}
