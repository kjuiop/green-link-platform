package com.greenlink.shopcore.domain.order.port;

import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderPage;
import com.greenlink.shopcore.domain.order.model.ShopOrderSearch;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ShopOrderRepository {
    ShopOrder save(ShopOrder order);
    Optional<ShopOrder> findByBrandIdAndOrderNo(Long brandId, String orderNo);
    Optional<ShopOrder> findByIdAndBrandId(Long id, Long brandId);

    /** 브랜드 안 주문 여러 건(순서 보장 없음, 장부 행 #1111) */
    List<ShopOrder> findAllByBrandIdAndIdIn(Long brandId, Collection<Long> ids);
    /** 직원 접수 저장 고유키로 찾는다(같은 요청 재전송이면 이미 만든 주문) */
    Optional<ShopOrder> findByBrandIdAndIdempotencyKey(Long brandId, String idempotencyKey);
    /** 브랜드 안에서 최신순. status·keyword는 없으면 조건에서 뺀다. keyword는 주문번호·주문자명·주문자 휴대폰 부분 일치. */
    ShopOrderPage search(Long brandId, ShopOrderSearch search, int page, int size);
    /** search 와 같은 조건의 건수 */
    long count(Long brandId, ShopOrderSearch search);
    /** search 와 같은 조건의 판매금액 합(없으면 0) */
    long sumAmount(Long brandId, ShopOrderSearch search);
    /** 브랜드 전체 미확인 주문 수({@link com.greenlink.shopcore.domain.order.model.ShopOrder#isUnchecked} 와 같은 기준) */
    long countUnchecked(Long brandId);
    long countCreatedSince(Long brandId, LocalDateTime from);
    /** from 이후 생성된 주문 중 statuses 인 주문의 금액 합(없으면 0) */
    long sumAmountCreatedSince(Long brandId, LocalDateTime from, Collection<ShopOrderStatus> statuses);
    boolean existsByBrandIdAndOrderNo(Long brandId, String orderNo);
    /** 결제대기이면서 만료 시각이 지난 주문. 한 번에 최대 500건. */
    List<ShopOrder> findPendingExpired(LocalDateTime now);
    Optional<ShopOrder> findById(Long id);
    /** 결제 완료이면서 다음 발주 시도 시각이 지난 주문(오래된 순). */
    List<ShopOrder> findDueForOnurim(LocalDateTime now, int limit);
    /** 발주 완료 + 진행이 끝나지 않음 + 배송 일시가 [from, to] + 마지막 확인이 checkedBefore 이전(또는 미확인). 오래 확인 안 한 순. */
    /** 고객별 statuses 주문 수·금액 합. 주문이 없는 고객은 결과에 없다. */
    java.util.Map<Long, com.greenlink.shopcore.domain.customer.model.CustomerOrderStats> statsByCustomer(
        Collection<Long> customerIds, Collection<ShopOrderStatus> statuses);
    /** 브랜드 안 고객의 주문, 최신순 limit 건 */
    List<ShopOrder> findRecentByCustomer(Long brandId, Long customerId, int limit);
    /** 브랜드 안 고객 주문의 주문자 이름·번호, 최신순 limit 건(#1142 주문자 추천) */
    List<com.greenlink.shopcore.domain.order.model.OrdererRecord> findRecentOrderers(Long brandId, Long customerId,
                                                                                       int limit);
    /** 브랜드 안 한 고객의 주문을 모두 다른 고객으로 옮긴다(휴대폰 번호 변경으로 고객을 합칠 때). 옮긴 건수. */
    int moveToCustomer(Long brandId, Long fromCustomerId, Long toCustomerId);
    List<ShopOrder> findProgressDue(LocalDateTime from, LocalDateTime to, LocalDateTime checkedBefore, int limit);

    /**
     * 비슷한 주문 판정 대상(#1083): 브랜드 안 배송 일시가 [from, to) 인 주문 중 취소(고객 주문 상태)·결제대기·만료를 뺀 것.
     * 배송 일시 순 최대 limit 건, 상품 줄 포함.
     */
    List<ShopOrder> findSameDayForDuplicate(Long brandId, LocalDateTime from, LocalDateTime to, int limit);

    /** 행 잠금(SELECT … FOR UPDATE)으로 읽는다. 호출한 쪽 트랜잭션이 끝날 때까지 같은 주문의 다른 결제 기록이 기다린다. */
    Optional<ShopOrder> findByIdForUpdate(Long id);
}
