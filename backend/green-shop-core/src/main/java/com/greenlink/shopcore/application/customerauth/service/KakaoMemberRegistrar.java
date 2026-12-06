package com.greenlink.shopcore.application.customerauth.service;

import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.customer.model.MemberAccount;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 카카오 회원 찾기/만들기(저장만, 카카오 호출은 밖에서). 새 트랜잭션이라 동시 첫 로그인으로 유니크 충돌이 나면
 * 호출한 쪽이 한 번 더 불러 먼저 만들어진 회원을 찾는다.
 */
@Service
public class KakaoMemberRegistrar {

    private final ShopCustomerRepository customerRepository;

    public KakaoMemberRegistrar(ShopCustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    /** 이 브랜드에서 카카오 id 로 이미 연결된 회원 */
    public java.util.Optional<ShopCustomer> findLinked(ShopBrand brand, String kakaoId) {
        return customerRepository.findByBrandIdAndKakaoId(brand.getId(), kakaoId);
    }

    /**
     * 카카오 id 로 연결된 회원 → 그대로, 같은 번호 비회원 → 회원 전환, 같은 번호 일반 회원 → 카카오 연결, 없으면 새 회원.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ShopCustomer register(ShopBrand brand, String phone, String name, MemberAccount kakaoAccount,
                                 LocalDateTime now) {
        var linked = customerRepository.findByBrandIdAndKakaoId(brand.getId(), kakaoAccount.getKakaoId());
        if (linked.isPresent()) {
            return linked.get();
        }
        ShopCustomer customer = customerRepository.findByBrandIdAndPhone(brand.getId(), phone)
            .map(found -> {
                found.joinWithKakao(name, kakaoAccount);
                return found;
            })
            .orElseGet(() -> ShopCustomer.newMember(brand.getId(), brand.getCompanyId(), phone, name, kakaoAccount, now));
        return customerRepository.saveMember(customer);
    }
}
