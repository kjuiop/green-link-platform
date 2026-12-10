package com.greenlink.shopcore.application.order.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.dto.IntakeCustomerContext;
import com.greenlink.shopcore.application.order.dto.IntakeCustomerOption;
import com.greenlink.shopcore.application.order.dto.IntakeOwnProductOption;
import com.greenlink.shopcore.application.order.dto.IntakeProductOption;

import java.util.List;

/**
 * 신규 주문 팝업에서 쓰는 조회(#1081). 고객·상품 관리 API 를 쓰면 그 메뉴가 꺼진 관리자는 주문을 받을 수 없어
 * 주문 관리 권한 아래에 필요한 값만 따로 둔다.
 */
public interface ShopOrderIntakeLookupUseCase {

    /** 이름·전화(숫자 부분 일치) 최대 10명. 2자 미만이면 빈 목록, 탈퇴 고객 제외 */
    List<IntakeCustomerOption> customers(ManagementActor actor, Long brandId, String keyword);

    /** 접수할 수 있는 판매 상품(온우림 삭제·비활성 제외, 숨긴 상품 포함) 최대 30개. 노출 상품 먼저 */
    List<IntakeProductOption> products(ManagementActor actor, Long brandId, String keyword);

    /** 사용 중인 자체 상품(#1099) 상품명·코드·규격 검색 최대 30개. 빈 검색어면 상품명순 */
    List<IntakeOwnProductOption> ownProducts(ManagementActor actor, Long brandId, String keyword);

    /** 고른 고객의 결제조건·메모·최근 주문 10건·상품별 최근 판매가(#1097). 다른 브랜드 고객이면 SHOP_CUSTOMER_001 */
    IntakeCustomerContext customerContext(ManagementActor actor, Long brandId, Long customerId);
}
