package com.greenlink.shopcore.domain.customer.port;

import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerPage;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment;

import java.util.List;
import java.util.Optional;

public interface ShopCustomerRepository {
    /**
     * 새 고객이면 만든다((brand_id, phone) 유니크 충돌 시 DataIntegrityViolationException).
     * 있는 고객이면 주문 정보(이름·최근 주문 시각)만 반영한다 — 메모는 {@link #saveMemo} 로만 바뀐다.
     */
    ShopCustomer save(ShopCustomer customer);
    /** 메모·수정자·수정 시각만 반영한다(주문 정보와 서로 덮어쓰지 않게). */
    ShopCustomer saveMemo(ShopCustomer customer);
    Optional<ShopCustomer> findByBrandIdAndPhone(Long brandId, String phone);
    /** 아이디는 소문자로 저장·조회한다 */
    Optional<ShopCustomer> findByBrandIdAndLoginId(Long brandId, String loginId);
    boolean existsByBrandIdAndLoginId(Long brandId, String loginId);
    Optional<ShopCustomer> findByBrandIdAndKakaoId(Long brandId, String kakaoId);
    /**
     * 회원 가입 저장: 새 회원이면 만들고, 있는 고객이면 유형·이름·계정만 반영한다(주문 정보·메모와 서로 덮어쓰지 않게).
     * 바로 반영해 (brand_id, phone)·(brand_id, login_id) 유니크 충돌이면 DataIntegrityViolationException.
     */
    ShopCustomer saveMember(ShopCustomer customer);
    /** 로그인 실패 횟수·잠금만 반영 */
    void saveLoginState(ShopCustomer customer);

    /** 비밀번호 해시와 로그인 상태(실패 횟수·잠금)만 반영 */
    void savePassword(ShopCustomer customer);

    /** 탈퇴: 계정 컬럼을 모두 비우고 유형·탈퇴 시각을 반영 */
    void saveWithdrawal(ShopCustomer customer);

    /** 휴대폰 번호 변경: 번호·메모(합친 경우)·최근 주문·토큰 무효 시각 */
    void savePhone(ShopCustomer customer);

    /** 회원에 합친 비회원 기록 삭제. 같은 번호로 바로 바꿀 수 있게 즉시 반영한다. */
    void deleteGuest(ShopCustomer guest);
    Optional<ShopCustomer> findByIdAndBrandId(Long id, Long brandId);

    /** 이 브랜드 고객 여러 명(입금 목록 이름 표시용, #1113) */
    List<ShopCustomer> findAllByBrandIdAndIdIn(Long brandId, java.util.Collection<Long> ids);
    /**
     * 브랜드 안에서 최근 주문순. keyword 는 이름·회사명 또는 전화·사업자번호 숫자 부분 일치,
     * segment 는 없으면 전체.
     */
    ShopCustomerPage search(Long brandId, String keyword, ShopCustomerSegment segment,
                            int page, int size);

    /** 직원 등록(#1095): 바로 insert 해 (brand_id, phone) 유니크 충돌이면 DataIntegrityViolationException */
    ShopCustomer register(ShopCustomer customer);

    /** 거래처 정보·이름·수정자만 반영(주문·메모·회원 컬럼과 서로 덮어쓰지 않게) */
    ShopCustomer saveProfile(ShopCustomer customer);

    /** 번호 여러 개로 이 브랜드 고객 찾기(#1220 엑셀 가져오기) */
    List<ShopCustomer> findAllByBrandIdAndPhoneIn(Long brandId, java.util.Collection<String> phones);

    /** 같은 사업자번호 고객(중복 경고용), 최근 등록순 최대 limit */
    List<ShopCustomer> findByBrandIdAndBizNo(Long brandId, String bizNo, int limit);
}
