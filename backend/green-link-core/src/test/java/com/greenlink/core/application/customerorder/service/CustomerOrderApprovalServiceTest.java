package com.greenlink.core.application.customerorder.service;

import com.greenlink.core.application.coupang.service.CoupangSecretResolver;
import com.greenlink.core.application.order.dto.OrderResult;
import com.greenlink.core.domain.coupang.model.CoupangCredential;
import com.greenlink.core.domain.coupang.model.CoupangCredentialSecret;
import com.greenlink.core.domain.coupang.model.CoupangOrderSheet;
import com.greenlink.core.domain.coupang.port.CoupangApiException;
import com.greenlink.core.domain.coupang.port.CoupangApiPort;
import com.greenlink.core.domain.coupang.port.CoupangCredentialRepository;
import com.greenlink.core.domain.customerorder.model.CustomerOrder;
import com.greenlink.core.domain.customerorder.model.CustomerOrderStatus;
import com.greenlink.core.domain.customerorder.model.OrderChannel;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.coupang.CoupangErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class CustomerOrderApprovalServiceTest {

    @Mock CustomerOrderStateService stateService;
    @Mock CoupangCredentialRepository credentialRepository;
    @Mock CoupangApiPort apiPort;
    @Mock CoupangSecretResolver secretResolver;

    CustomerOrderApprovalService service;

    @BeforeEach
    void setUp() {
        service = new CustomerOrderApprovalService(stateService, credentialRepository, apiPort, secretResolver, true);
    }

    private CustomerOrder coupangOrder() {
        CustomerOrder.CoupangMeta meta = new CustomerOrder.CoupangMeta(1L, 100L, 200L, "ACCEPT", List.of(), "{}");
        return CustomerOrder.of(3L, 5L, OrderChannel.COUPANG, CustomerOrderStatus.PENDING, "a", "b", "c", "d", "e",
                "f", "g", 1000, LocalDateTime.now(), null, null, LocalDateTime.now(), meta);
    }

    private void stubCredential() {
        CoupangCredential credential = CoupangCredential.create(5L, "A001", "x", "y", LocalDate.now(), true);
        given(credentialRepository.findByCompanyId(5L)).willReturn(Optional.of(credential));
        given(secretResolver.resolve(credential)).willReturn(new CoupangCredentialSecret("A001", "ak", "sk"));
    }

    private CoupangOrderSheet liveSheet(String status) {
        return new CoupangOrderSheet(100L, 200L, status, LocalDateTime.now(), "a", "b", "c", "d", "e", "f", "g",
                List.of(), 1000, "{}");
    }

    @Test
    void 쿠팡에서_주문이_사라졌으면_취소처리하고_승인하지_않는다() {
        given(stateService.loadApprovable(5L, 3L)).willReturn(coupangOrder());
        stubCredential();
        given(apiPort.fetchOrderSheet(any(), anyLong(), anyLong())).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.approve(5L, 3L, cid -> null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(CoupangErrorCode.CANCELED_ON_COUPANG);

        verify(stateService).markCanceled(3L);
        verify(stateService, never()).approve(any(), anyLong(), any(), any());
    }

    @Test
    void 결제완료가_아닌_상태면_승인하지_않는다() {
        given(stateService.loadApprovable(5L, 3L)).willReturn(coupangOrder());
        stubCredential();
        given(apiPort.fetchOrderSheet(any(), anyLong(), anyLong())).willReturn(Optional.of(liveSheet("CANCEL")));

        assertThatThrownBy(() -> service.approve(5L, 3L, cid -> null)).isInstanceOf(BusinessException.class);

        verify(stateService, never()).approve(any(), anyLong(), any(), any());
    }

    @Test
    void 쿠팡_조회가_실패하면_VERIFY_FAILED로_승인하지_않는다() {
        given(stateService.loadApprovable(5L, 3L)).willReturn(coupangOrder());
        stubCredential();
        given(apiPort.fetchOrderSheet(any(), anyLong(), anyLong())).willThrow(new CoupangApiException(500, "boom"));

        assertThatThrownBy(() -> service.approve(5L, 3L, cid -> null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(CoupangErrorCode.VERIFY_FAILED);

        verify(stateService, never()).approve(any(), anyLong(), any(), any());
    }

    @Test
    void 연동_키가_없으면_승인하지_않는다() {
        given(stateService.loadApprovable(5L, 3L)).willReturn(coupangOrder());
        given(credentialRepository.findByCompanyId(5L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.approve(5L, 3L, cid -> null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(CoupangErrorCode.CREDENTIAL_NOT_FOUND);
    }

    @Test
    void 쿠팡에서_결제완료_상태면_승인을_위임한다() {
        given(stateService.loadApprovable(5L, 3L)).willReturn(coupangOrder());
        stubCredential();
        given(apiPort.fetchOrderSheet(any(), anyLong(), anyLong())).willReturn(Optional.of(liveSheet("INSTRUCT")));
        OrderResult created = mock(OrderResult.class);
        given(stateService.approve(any(), anyLong(), any(), any())).willReturn(created);

        assertThat(service.approve(5L, 3L, cid -> null)).isSameAs(created);
    }

    @Test
    void 쿠팡이_아닌_채널은_쿠팡을_호출하지_않고_승인한다() {
        CustomerOrder direct = CustomerOrder.of(3L, 5L, OrderChannel.DIRECT, CustomerOrderStatus.PENDING, "a", "b",
                "c", "d", "e", "f", "g", 1000, LocalDateTime.now(), null, null, LocalDateTime.now(), null);
        given(stateService.loadApprovable(5L, 3L)).willReturn(direct);
        OrderResult created = mock(OrderResult.class);
        given(stateService.approve(any(), anyLong(), any(), any())).willReturn(created);

        assertThat(service.approve(5L, 3L, cid -> null)).isSameAs(created);

        verifyNoInteractions(apiPort, credentialRepository);
    }
}
