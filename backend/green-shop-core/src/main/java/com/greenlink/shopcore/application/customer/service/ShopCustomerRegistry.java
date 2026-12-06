package com.greenlink.shopcore.application.customer.service;

import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 주문 접수 때 보내는 분 휴대폰으로 고객을 찾거나 비회원으로 만든다.
 * 새 트랜잭션: 같은 번호 동시 주문으로 유니크 충돌이 나도 주문 트랜잭션은 그대로 두고, 호출한 쪽이 한 번 더 부르면
 * 새 트랜잭션(새 스냅샷)에서 먼저 만들어진 고객을 찾는다.
 */
@Service
public class ShopCustomerRegistry {

    private final ShopCustomerRepository customerRepository;

    public ShopCustomerRegistry(ShopCustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Long recordOrder(Long brandId, Long companyId, String phone, String ordererName, LocalDateTime now) {
        ShopCustomer customer = customerRepository.findByBrandIdAndPhone(brandId, phone)
            .map(found -> {
                found.recordOrder(ordererName, now);
                return found;
            })
            .orElseGet(() -> ShopCustomer.guest(brandId, companyId, phone, ordererName, now));
        return customerRepository.save(customer).getId();
    }

    /**
     * 로그인한 회원의 주문: 그 회원에 연결하고 최근 주문 시각만 갱신.
     * 회원이 아니거나(탈퇴) 지금 계정 가입 전에 발급된 토큰이면 null.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Long recordMemberOrder(Long brandId, Long customerId, LocalDateTime tokenIssuedAt, LocalDateTime now) {
        return customerRepository.findByIdAndBrandId(customerId, brandId)
            .filter(c -> c.acceptsToken(tokenIssuedAt))
            .map(member -> {
                member.recordOrder(null, now);
                return customerRepository.save(member).getId();
            })
            .orElse(null);
    }
}
