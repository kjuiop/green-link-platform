package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.shopservice.dto.ShopOrderStatusResult;
import com.greenlink.core.domain.company.model.BusinessStatus;
import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.company.model.CompanyStatus;
import com.greenlink.core.domain.company.model.CompanyType;
import com.greenlink.core.domain.company.port.CompanyRepository;
import com.greenlink.core.domain.order.model.Order;
import com.greenlink.core.domain.order.model.OrderStatus;
import com.greenlink.core.domain.order.port.OrderRepository;
import com.greenlink.core.domain.shopservice.model.ShopOrderLink;
import com.greenlink.core.domain.shopservice.port.ShopOrderLinkRepository;
import com.greenlink.core.global.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

@ExtendWith(MockitoExtension.class)
class ShopOrderStatusServiceTest {

    @Mock ShopOrderLinkRepository linkRepository;
    @Mock OrderRepository orderRepository;
    @Mock CompanyRepository companyRepository;
    ShopOrderStatusService service;

    @BeforeEach
    void setUp() {
        service = new ShopOrderStatusService(linkRepository, orderRepository, companyRepository,
                new ShopOrderingCompanyAllowlist((companyId, feature) -> Long.valueOf(7L).equals(companyId)));
    }

    @Test
    void 주문_상태와_수주사명을_돌려준다() {
        Order order = mock(Order.class);
        given(order.getId()).willReturn(500L);
        given(order.getOrderNumber()).willReturn("DF-1");
        given(order.getStatus()).willReturn(OrderStatus.DELIVERED);
        given(order.getTotalAmount()).willReturn(53000L);
        given(order.getVendorCompanyId()).willReturn(1L);
        given(order.getCompletedAt()).willReturn("2026-12-24 11:00");
        given(linkRepository.findByExternalRef("shop-1"))
                .willReturn(Optional.of(ShopOrderLink.of(1L, "shop-1", 500L, 7L)));
        given(orderRepository.findById(500L)).willReturn(Optional.of(order));
        given(companyRepository.findById(1L)).willReturn(Optional.of(Company.of(1L, null, "가게", "대표", "02", null,
                "서울", "", CompanyType.VENDOR, CompanyStatus.ACTIVE, true, null, null, null, null, null,
                BusinessStatus.OPEN)));

        ShopOrderStatusResult result = service.getStatus("shop-1");

        assertThat(result.status()).isEqualTo("DELIVERED");
        assertThat(result.vendorCompanyName()).isEqualTo("가게");
        assertThat(result.completedAt()).isEqualTo("2026-12-24 11:00");
    }

    @Test
    void 연동되지_않은_externalRef는_404다() {
        given(linkRepository.findByExternalRef("none")).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getStatus("none")).isInstanceOf(BusinessException.class);
    }

    @Test
    void 허용되지_않은_발주사의_주문은_조회할_수_없다() {
        given(linkRepository.findByExternalRef("shop-1"))
                .willReturn(Optional.of(ShopOrderLink.of(1L, "shop-1", 500L, 99L)));

        assertThatThrownBy(() -> service.getStatus("shop-1")).isInstanceOf(BusinessException.class);
    }
}
