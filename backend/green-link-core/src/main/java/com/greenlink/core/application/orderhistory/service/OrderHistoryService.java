package com.greenlink.core.application.orderhistory.service;

import com.greenlink.core.application.orderhistory.OrderActorContext;

import com.greenlink.core.application.orderhistory.dto.OrderHistoryResult;
import com.greenlink.core.application.orderhistory.usecase.GetOrderHistoryUseCase;
import com.greenlink.core.application.orderhistory.usecase.RecordOrderHistoryUseCase;
import com.greenlink.core.domain.admin.model.Admin;
import com.greenlink.core.domain.admin.port.AdminRepository;
import com.greenlink.core.domain.company.port.CompanyRepository;
import com.greenlink.core.domain.orderhistory.model.OrderHistory;
import com.greenlink.core.domain.orderhistory.model.OrderHistoryAction;
import com.greenlink.core.domain.orderhistory.port.OrderHistoryRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class OrderHistoryService implements RecordOrderHistoryUseCase, GetOrderHistoryUseCase {

    private static final int DETAIL_MAX = 500;

    private final OrderHistoryRepository orderHistoryRepository;
    private final AdminRepository adminRepository;
    private final CompanyRepository companyRepository;

    public OrderHistoryService(OrderHistoryRepository orderHistoryRepository,
                               AdminRepository adminRepository,
                               CompanyRepository companyRepository) {
        this.orderHistoryRepository = orderHistoryRepository;
        this.adminRepository = adminRepository;
        this.companyRepository = companyRepository;
    }

    @Override
    @Transactional
    public void record(Long orderId, OrderHistoryAction action, String detail) {
        OrderActorContext.Actor acting = OrderActorContext.current();
        ActorInfo actor = acting != null ? actorOf(acting.adminId()) : resolveActor();
        String text = acting != null ? withNote(detail, acting.note()) : detail;
        orderHistoryRepository.save(
                OrderHistory.create(orderId, action, text, actor.company(), actor.name(), actor.adminId()));
    }

    @Override
    public List<OrderHistoryResult> getHistory(Long orderId) {
        return orderHistoryRepository.findAllByOrderId(orderId).stream()
                .map(h -> new OrderHistoryResult(
                        h.getId(), h.getOrderId(), h.getAction(), h.getDetail(),
                        h.getActorCompany(), h.getActorName(), h.getActorAdminId(), h.getCreatedAt()))
                .toList();
    }

    /** 이력 내용 칸은 500자 — 표시(note)는 늘 남기고 넘치면 앞 내용을 줄인다 */
    static String withNote(String detail, String note) {
        if (note == null || note.isBlank()) return detail;
        if (detail == null || detail.isBlank()) return note;
        String suffix = " · " + note;
        int room = DETAIL_MAX - suffix.length();
        String head = detail.length() > room ? detail.substring(0, Math.max(0, room - 1)) + "…" : detail;
        return head + suffix;
    }

    private record ActorInfo(String company, String name, Long adminId) {}

    private ActorInfo resolveActor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) return new ActorInfo(null, null, null);
        try {
            return actorOf(Long.parseLong(String.valueOf(auth.getPrincipal())));
        } catch (NumberFormatException e) {
            return new ActorInfo(null, null, null);
        }
    }

    private ActorInfo actorOf(Long adminId) {
        if (adminId == null) return new ActorInfo(null, null, null);
        Admin admin = adminRepository.findById(adminId).orElse(null);
        if (admin == null) return new ActorInfo(null, null, null);
        String companyName = null;
        if (admin.getCompanyId() != null) {
            companyName = companyRepository.findById(admin.getCompanyId())
                    .map(c -> c.getCompanyName())
                    .orElse(null);
        }
        return new ActorInfo(companyName, admin.getName(), adminId);
    }
}
