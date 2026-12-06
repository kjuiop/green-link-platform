package com.greenlink.shopcore.domain.point.port;

import com.greenlink.shopcore.domain.point.model.PointTransaction;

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

    /** 고객 내역 최신순. since 가 있으면 그 이후 거래만(지금 계정 가입 이후). */
    List<PointTransaction> findRecent(Long brandId, Long customerId, LocalDateTime since, int limit);

    /** 고객 기록을 합칠 때 거래 내역을 옮긴다(잔액은 호출자가 옮긴다). */
    void moveTransactions(Long brandId, Long fromCustomerId, Long toCustomerId);
}
