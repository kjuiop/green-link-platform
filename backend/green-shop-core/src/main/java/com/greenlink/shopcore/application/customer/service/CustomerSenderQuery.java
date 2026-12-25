package com.greenlink.shopcore.application.customer.service;

import com.greenlink.shopcore.domain.customer.model.SenderSuggestion;
import com.greenlink.shopcore.domain.customer.model.SenderSuggestions;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerContactRepository;
import com.greenlink.shopcore.domain.order.model.OrdererRecord;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 고객의 주문자(보내는 분) 추천 목록(#1142, C안): 대표번호(#1144) + 등록 연락처 + 지난 주문 주문자.
 * 권한·본인 확인은 부르는 쪽(관리 서비스·회원 서비스)이 먼저 끝낸다.
 */
@Component
public class CustomerSenderQuery {

    private final ShopCustomerContactRepository contactRepository;
    private final ShopOrderRepository orderRepository;

    public CustomerSenderQuery(ShopCustomerContactRepository contactRepository, ShopOrderRepository orderRepository) {
        this.contactRepository = contactRepository;
        this.orderRepository = orderRepository;
    }

    public List<SenderSuggestion> forCustomer(ShopCustomer customer) {
        return forCustomer(customer, orderRepository.findRecentOrderers(customer.getBrandId(), customer.getId(),
            SenderSuggestions.RECENT_ORDERS));
    }

    /** 지난 주문을 이미 읽어 둔 경우(주문 접수 고객 정보) — 최근 순 주문자 목록을 넘긴다. 맨 위는 고객 대표번호 */
    public List<SenderSuggestion> forCustomer(ShopCustomer customer, List<OrdererRecord> recentOrderers) {
        return SenderSuggestions.merge(customer.getName(), customer.getPhone(),
            contactRepository.findByCustomer(customer.getBrandId(), customer.getId()), recentOrderers,
            SenderSuggestions.MAX);
    }
}
