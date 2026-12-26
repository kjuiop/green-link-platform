package com.greenlink.core.application.orderhistory.service;

import com.greenlink.core.application.orderhistory.OrderActorContext;
import com.greenlink.core.domain.admin.model.Admin;
import com.greenlink.core.domain.admin.port.AdminRepository;
import com.greenlink.core.domain.company.port.CompanyRepository;
import com.greenlink.core.domain.orderhistory.model.OrderHistory;
import com.greenlink.core.domain.orderhistory.model.OrderHistoryAction;
import com.greenlink.core.domain.orderhistory.port.OrderHistoryRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** 샵어드민 내부 API 의 이력 작업자(#1198) — 범위 안에서는 넘겨받은 계정·표시, 밖에서는 로그인 사용자(기존 그대로) */
class OrderHistoryActorTest {

    OrderHistoryRepository histories = mock(OrderHistoryRepository.class);
    AdminRepository admins = mock(AdminRepository.class);
    CompanyRepository companies = mock(CompanyRepository.class);
    OrderHistoryService service = new OrderHistoryService(histories, admins, companies);

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private OrderHistory saved() {
        ArgumentCaptor<OrderHistory> c = ArgumentCaptor.forClass(OrderHistory.class);
        verify(histories).save(c.capture());
        return c.getValue();
    }

    @Test
    void 범위_안에서는_넘겨받은_담당자의_회사_이름으로_남기고_내용_끝에_표시를_붙인다() {
        Admin a = mock(Admin.class);
        given(a.getCompanyId()).willReturn(7L);
        given(a.getName()).willReturn("김담당");
        given(admins.findById(21L)).willReturn(Optional.of(a));
        com.greenlink.core.domain.company.model.Company company = mock(com.greenlink.core.domain.company.model.Company.class);
        given(company.getCompanyName()).willReturn("샵테스트회사");
        given(companies.findById(7L)).willReturn(Optional.of(company));

        OrderActorContext.runAs(21L, "샵어드민에서 수정", () -> {
            service.record(1L, OrderHistoryAction.UPDATED, "주소: A → B");
            return null;
        });

        OrderHistory h = saved();
        assertThat(h.getActorCompany()).isEqualTo("샵테스트회사");
        assertThat(h.getActorName()).isEqualTo("김담당");
        assertThat(h.getActorAdminId()).isEqualTo(21L);
        assertThat(h.getDetail()).isEqualTo("주소: A → B · 샵어드민에서 수정");
    }

    @Test
    void 범위_안_작업자가_없으면_작업자는_비우고_표시만() {
        OrderActorContext.runAs(null, "샵어드민에서 수정", () -> {
            service.record(1L, OrderHistoryAction.UPDATED, "주소: A → B");
            return null;
        });
        OrderHistory h = saved();
        assertThat(h.getActorName()).isNull();
        assertThat(h.getActorAdminId()).isNull();
        assertThat(h.getDetail()).endsWith("· 샵어드민에서 수정");
    }

    @Test
    void 범위_밖은_예전처럼_로그인_사용자_없으면_비어_있다() {
        service.record(1L, OrderHistoryAction.UPDATED, "주소: A → B");
        OrderHistory h = saved();
        assertThat(h.getActorAdminId()).isNull();
        assertThat(h.getDetail()).isEqualTo("주소: A → B");
        verify(admins, org.mockito.Mockito.never()).findById(anyLong());
    }

    @Test
    void 내용이_길어도_표시는_남기고_500자를_넘지_않는다() {
        String text = OrderHistoryService.withNote("가".repeat(600), "샵어드민에서 수정");
        assertThat(text).hasSizeLessThanOrEqualTo(500).endsWith(" · 샵어드민에서 수정");
        assertThat(OrderHistoryService.withNote(null, "샵어드민에서 수정")).isEqualTo("샵어드민에서 수정");
        assertThat(OrderHistoryService.withNote("내용", null)).isEqualTo("내용");
    }
}
