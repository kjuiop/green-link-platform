package com.greenlink.shopcore.application.customer;

import com.greenlink.shopcore.application.auth.dto.VerifiedIdentity;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.customer.dto.CustomerDetailView;
import com.greenlink.shopcore.application.customer.dto.CustomerListView;
import com.greenlink.shopcore.application.customer.service.ShopCustomerManagementService;
import com.greenlink.shopcore.application.customer.service.ShopCustomerProfileWriter;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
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
    @Mock ShopBrandRepository brandRepository;
    @Mock ShopCustomerProfileWriter profileWriter;

    ShopCustomerManagementService service;

    @BeforeEach
    void setUp() {
        service = new ShopCustomerManagementService(customerRepository, orderRepository, brandAccess, identityVerifier,
            Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE), audit, brandRepository, profileWriter);
    }

    private static ShopCustomer customer(long id, String memo) {
        return ShopCustomer.restore(id, 1L, 7L, "01012345678", "홍길동", ShopCustomerType.GUEST, memo, null, null,
            null, NOW.minusDays(3), NOW.minusDays(1));
    }

    @Test
    void 목록은_결제_완료_이후_주문으로_계산한_주문_수와_합계를_붙이고_주문이_없으면_0이다() {
        given(customerRepository.search(1L, "1234", ShopCustomerType.GUEST, null, 0, 20))
            .willReturn(new ShopCustomerPage(List.of(customer(55L, null), customer(56L, null)), 2, 0, 20));
        given(orderRepository.statsByCustomer(List.of(55L, 56L), ShopOrderStatus.PAID_STATUSES))
            .willReturn(Map.of(55L, new CustomerOrderStats(2, 140000)));

        CustomerListView view = service.list(BRAND_ADMIN, 1L, "1234", ShopCustomerType.GUEST, null, 0, 20);

        assertThat(view.items()).hasSize(2);
        assertThat(view.items().get(0).stats()).isEqualTo(new CustomerOrderStats(2, 140000));
        assertThat(view.items().get(1).stats()).isEqualTo(CustomerOrderStats.EMPTY);
        verify(brandAccess).requireAccess(9L, ShopRole.BRAND_ADMIN, 7L, 1L);
    }

    @Test
    void 목록_크기는_1에서_100으로_맞춘다() {
        given(customerRepository.search(1L, null, null, null, 0, 100)).willReturn(new ShopCustomerPage(List.of(), 0, 0, 100));

        service.list(BRAND_ADMIN, 1L, null, null, null, -1, 500);

        verify(orderRepository, never()).statsByCustomer(any(), any());
    }

    @Test
    void 브랜드_권한이_없으면_목록_상세_메모_모두_거부한다() {
        ShopBusinessException denied = new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED);
        willThrow(denied).given(brandAccess).requireAccess(9L, ShopRole.BRAND_ADMIN, 7L, 2L);

        assertThatThrownBy(() -> service.list(BRAND_ADMIN, 2L, null, null, null, 0, 20)).isSameAs(denied);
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

    // ---- 거래처 등록·수정·중복(#1095) ----

    private static com.greenlink.shopcore.application.customer.dto.CustomerProfileCommand registerCommand(String phone) {
        return new com.greenlink.shopcore.application.customer.dto.CustomerProfileCommand(phone, "한빛건설",
            new com.greenlink.shopcore.domain.customer.model.CustomerProfile(
                com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment.BUSINESS, "한빛건설(주)", "김과장",
                "123-45-67890", null, com.greenlink.shopcore.domain.order.model.PaymentTerms.MONTHLY));
    }

    private void readyToRegister() {
        org.mockito.Mockito.lenient().when(brandRepository.findById(1L)).thenReturn(Optional.of(
            com.greenlink.shopcore.domain.brand.model.ShopBrand.of(1L, 7L, "AI flower", null)));
        given(identityVerifier.getAccount(9L))
            .willReturn(new VerifiedIdentity(9L, "brand01", "김관리", 7L, "AI flower", true, true, true, false));
        org.mockito.Mockito.lenient().when(orderRepository.statsByCustomer(any(), any())).thenReturn(Map.of());
    }

    @Test
    void 등록하면_유선_번호를_숫자로_정리해_브랜드_회사로_만들고_writer_로_저장한다() {
        readyToRegister();
        given(customerRepository.findByBrandIdAndPhone(1L, "025551234")).willReturn(Optional.empty());
        ShopCustomer saved = customer(77L, null);
        org.mockito.ArgumentCaptor<ShopCustomer> arg = org.mockito.ArgumentCaptor.forClass(ShopCustomer.class);
        given(profileWriter.register(arg.capture())).willReturn(saved);

        CustomerDetailView view = service.register(BRAND_ADMIN, 1L, registerCommand("02-555-1234"));

        assertThat(view.customer()).isSameAs(saved);
        ShopCustomer c = arg.getValue();
        assertThat(c.getPhone()).isEqualTo("025551234");
        assertThat(c.getCompanyId()).isEqualTo(7L);
        assertThat(c.getProfile().bizNo()).isEqualTo("1234567890");
        assertThat(c.getProfileUpdatedByName()).isEqualTo("김관리");
        verify(brandAccess).requireAccess(9L, ShopRole.BRAND_ADMIN, 7L, 1L);
    }

    @Test
    void 같은_전화번호가_있거나_저장_중_유니크_충돌이면_SHOP_CUSTOMER_004() {
        readyToRegister();
        given(customerRepository.findByBrandIdAndPhone(1L, "025551234"))
            .willReturn(Optional.of(customer(55L, null)))
            .willReturn(Optional.empty());

        assertCode(() -> service.register(BRAND_ADMIN, 1L, registerCommand("025551234")),
            ShopErrorCode.CUSTOMER_PHONE_DUPLICATE);
        verify(profileWriter, never()).register(any());

        given(profileWriter.register(any())).willThrow(new org.springframework.dao.DataIntegrityViolationException("uk"));
        assertCode(() -> service.register(BRAND_ADMIN, 1L, registerCommand("025551234")),
            ShopErrorCode.CUSTOMER_PHONE_DUPLICATE);
    }

    @Test
    void 잘못된_번호나_값은_저장_전에_거부하고_다른_브랜드는_접근을_막는다() {
        assertCode(() -> service.register(BRAND_ADMIN, 1L, registerCommand("1234")),
            ShopErrorCode.CUSTOMER_PHONE_FIELD_INVALID);
        var badBiz = new com.greenlink.shopcore.application.customer.dto.CustomerProfileCommand("025551234", "한빛",
            new com.greenlink.shopcore.domain.customer.model.CustomerProfile(null, null, null, "123", null, null));
        assertCode(() -> service.register(BRAND_ADMIN, 1L, badBiz), ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);

        ShopBusinessException denied = new ShopBusinessException(ShopErrorCode.ACCESS_MANAGE_FORBIDDEN);
        willThrow(denied).given(brandAccess).requireAccess(9L, ShopRole.BRAND_ADMIN, 7L, 2L);
        assertThatThrownBy(() -> service.register(BRAND_ADMIN, 2L, registerCommand("025551234"))).isSameAs(denied);
        assertThatThrownBy(() -> service.updateProfile(BRAND_ADMIN, 2L, 55L, registerCommand(null))).isSameAs(denied);
        assertThatThrownBy(() -> service.duplicates(BRAND_ADMIN, 2L, "025551234", null)).isSameAs(denied);
        verify(profileWriter, never()).register(any());
        verify(profileWriter, never()).saveProfile(any(), any());
    }

    @Test
    void 정보_수정은_바뀐_항목과_함께_writer_로_저장하고_안_바뀌면_저장하지_않는다() {
        readyToRegister();
        ShopCustomer c = customer(55L, null);
        given(customerRepository.findByIdAndBrandId(55L, 1L)).willReturn(Optional.of(c));
        given(profileWriter.saveProfile(any(), any())).willAnswer(inv -> inv.getArgument(0));

        service.updateProfile(BRAND_ADMIN, 1L, 55L, registerCommand(null));

        verify(profileWriter).saveProfile(c, List.of("이름", "구분", "회사명", "담당자", "사업자번호", "결제조건"));
        assertThat(c.getPhone()).isEqualTo("01012345678");

        org.mockito.Mockito.clearInvocations(profileWriter);
        service.updateProfile(BRAND_ADMIN, 1L, 55L, registerCommand(null));
        verify(profileWriter, never()).saveProfile(any(), any());
    }

    @Test
    void 중복_찾기는_같은_번호와_같은_사업자번호를_주고_형식이_안_맞는_값은_찾지_않는다() {
        ShopCustomer same = customer(55L, null);
        given(customerRepository.findByBrandIdAndPhone(1L, "01012345678")).willReturn(Optional.of(same));
        given(customerRepository.findByBrandIdAndBizNo(1L, "1234567890", 5)).willReturn(List.of(same));

        var found = service.duplicates(BRAND_ADMIN, 1L, "010-1234-5678", "123-45-67890");

        assertThat(found.samePhone()).isSameAs(same);
        assertThat(found.sameBizNo()).containsExactly(same);

        var none = service.duplicates(BRAND_ADMIN, 1L, " ", "123");
        assertThat(none.samePhone()).isNull();
        assertThat(none.sameBizNo()).isEmpty();
        verify(customerRepository, org.mockito.Mockito.times(1)).findByBrandIdAndBizNo(anyLong(), any(),
            org.mockito.ArgumentMatchers.anyInt());
    }

    private static void assertCode(Runnable r, ShopErrorCode code) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }
}
