package com.greenlink.shopcore.application.customerauth.service;

import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.customer.model.MemberAccount;
import com.greenlink.shopcore.domain.customer.model.MemberConsent;
import com.greenlink.shopcore.domain.customer.model.MemberProfile;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerType;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class KakaoMemberRegistrarTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 10, 0);
    private static final String PHONE = "01012345678";
    private static final ShopBrand BRAND = ShopBrand.of(1L, 7L, "AI flower", "ai-flower", null);

    @Mock ShopCustomerRepository customerRepository;
    KakaoMemberRegistrar registrar;

    @BeforeEach
    void setUp() {
        registrar = new KakaoMemberRegistrar(customerRepository);
        given(customerRepository.findByBrandIdAndKakaoId(1L, "k1")).willReturn(Optional.empty());
        given(customerRepository.findByBrandIdAndPhone(1L, PHONE)).willReturn(Optional.empty());
        given(customerRepository.saveMember(any())).willAnswer(inv -> inv.getArgument(0));
    }

    private static MemberAccount kakao(String id) {
        return MemberAccount.kakao(id, MemberProfile.EMPTY, new MemberConsent("v1", "v1", NOW, null, false, null), NOW);
    }

    private static ShopCustomer generalMember(String linkedKakao) {
        MemberAccount account = new MemberAccount("minsu01", "hash", linkedKakao, MemberProfile.EMPTY,
            new MemberConsent("v1", "v1", NOW, null, false, null), NOW, 0, null);
        return ShopCustomer.restore(30L, 1L, 7L, PHONE, "김민수", ShopCustomerType.MEMBER, null, null, null, null, NOW, null)
            .withAccount(account);
    }

    @Test
    void 카카오로_연결된_회원이면_그대로_로그인한다() {
        ShopCustomer linked = generalMember("k1");
        given(customerRepository.findByBrandIdAndKakaoId(1L, "k1")).willReturn(Optional.of(linked));

        assertThat(registrar.register(BRAND, PHONE, "김민수", kakao("k1"), NOW)).isSameAs(linked);
        verify(customerRepository, never()).saveMember(any());
    }

    @Test
    void 같은_번호_비회원은_카카오_회원으로_전환한다() {
        ShopCustomer guest = ShopCustomer.restore(12L, 1L, 7L, PHONE, "주문자", ShopCustomerType.GUEST, null, null, null,
            null, NOW, NOW);
        given(customerRepository.findByBrandIdAndPhone(1L, PHONE)).willReturn(Optional.of(guest));

        ShopCustomer saved = registrar.register(BRAND, PHONE, "김민수", kakao("k1"), NOW);

        assertThat(saved.getId()).isEqualTo(12L);
        assertThat(saved.getType()).isEqualTo(ShopCustomerType.MEMBER);
        assertThat(saved.getName()).isEqualTo("김민수");
        assertThat(saved.getAccount().getKakaoId()).isEqualTo("k1");
        assertThat(saved.getAccount().hasPassword()).isFalse();
    }

    @Test
    void 같은_번호_일반_회원에는_카카오를_연결하고_아이디_로그인도_유지한다() {
        ShopCustomer member = generalMember(null);
        given(customerRepository.findByBrandIdAndPhone(1L, PHONE)).willReturn(Optional.of(member));

        ShopCustomer saved = registrar.register(BRAND, PHONE, "다른이름", kakao("k1"), NOW);

        assertThat(saved.getAccount().getKakaoId()).isEqualTo("k1");
        assertThat(saved.getAccount().getLoginId()).isEqualTo("minsu01");
        assertThat(saved.getAccount().hasPassword()).isTrue();
        assertThat(saved.getName()).isEqualTo("김민수");
    }

    @Test
    void 같은_번호가_다른_카카오_계정과_연결돼_있으면_거부한다() {
        given(customerRepository.findByBrandIdAndPhone(1L, PHONE)).willReturn(Optional.of(generalMember("k0")));

        assertThatThrownBy(() -> registrar.register(BRAND, PHONE, "김민수", kakao("k1"), NOW))
            .extracting("errorCode").isEqualTo(ShopErrorCode.KAKAO_ALREADY_LINKED);
        verify(customerRepository, never()).saveMember(any());
    }

    @Test
    void 처음이면_새_카카오_회원을_만든다() {
        registrar.register(BRAND, PHONE, "김민수", kakao("k1"), NOW);

        ArgumentCaptor<ShopCustomer> saved = ArgumentCaptor.forClass(ShopCustomer.class);
        verify(customerRepository).saveMember(saved.capture());
        assertThat(saved.getValue().getId()).isNull();
        assertThat(saved.getValue().getPhone()).isEqualTo(PHONE);
        assertThat(saved.getValue().getCompanyId()).isEqualTo(7L);
        assertThat(saved.getValue().getAccount().getKakaoId()).isEqualTo("k1");
    }
}
