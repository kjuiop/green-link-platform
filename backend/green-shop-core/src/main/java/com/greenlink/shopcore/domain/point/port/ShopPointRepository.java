package com.greenlink.shopcore.domain.point.port;

import com.greenlink.shopcore.domain.point.model.PointTransaction;

import com.greenlink.shopcore.domain.point.model.PointTransactionType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.OptionalLong;

/** 고객 포인트 잔액·거래 내역. 잔액은 조건부 원자 갱신으로만 바꾼다(동시 요청에도 음수가 되지 않게). */
public interface ShopPointRepository {

    long balanceOf(Long customerId);

    /** 잔액을 늘리고 바뀐 잔액을 돌려준다. */
    long increase(Long customerId, long amount);

    /** 잔액이 충분할 때만 줄이고 바뀐 잔액을 돌려준다. 모자라면 empty. */
    OptionalLong decrease(Long customerId, long amount);

    PointTransaction append(PointTransaction transaction);

    boolean existsEarn(Long orderId);

    /** 같은 dedupKey 거래가 있는지(#1220 이관 중복 방지) */
    boolean existsDedupKey(String dedupKey);

    /** 고객 내역 최신순. since 가 있으면 그 이후 거래만(지금 계정 가입 이후). */
    List<PointTransaction> findRecent(Long brandId, Long customerId, LocalDateTime since, int limit);

    /** 고객 기록을 합칠 때 거래 내역을 옮긴다(잔액은 호출자가 옮긴다). */
    void moveTransactions(Long brandId, Long fromCustomerId, Long toCustomerId);

    /** 판매주문 적립(#1207): 그 주문의 고객별 순적립·줄 수(잠그며 읽기 — 같은 트랜잭션에서 이어 쓴다) */
    List<OrderNet> orderNetsForUpdate(Long orderId);

    /** 주문별 순적립(목록·상세 표시용) */
    java.util.Map<Long, Long> orderNets(java.util.Collection<Long> orderIds);

    /** 고객 누적 — 유형·증감별 합(부호 있음) */
    List<TypeTotal> totalsByType(Long brandId, Long customerId);

    /** 고객 여러 명 잔액 */
    java.util.Map<Long, Long> balancesOf(java.util.Collection<Long> customerIds);

    /** 판매주문 적립 취소는 잔액이 모자라도 기록한다(사용·차감 뒤 환수 — 음수 허용). 바뀐 잔액 */
    long add(Long customerId, long delta);

    record OrderNet(Long customerId, long net, int count) {}

    record TypeTotal(PointTransactionType type, boolean positive, long sum) {}
}
