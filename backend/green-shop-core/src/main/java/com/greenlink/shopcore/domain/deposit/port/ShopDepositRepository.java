package com.greenlink.shopcore.domain.deposit.port;

import com.greenlink.shopcore.domain.deposit.model.OrderAllocation;
import com.greenlink.shopcore.domain.deposit.model.ReceivablePage;
import com.greenlink.shopcore.domain.deposit.model.ShopDeposit;
import com.greenlink.shopcore.domain.deposit.model.ShopDepositPage;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ShopDepositRepository {

    /** 입금과 배분을 저장한다(새 배분은 insert, 해제는 released_at 반영) */
    ShopDeposit save(ShopDeposit deposit);

    Optional<ShopDeposit> findByIdAndBrandId(Long id, Long brandId);

    /** 입금 행 잠금(추가 배분·해제·취소가 미배분 한도를 함께 지키도록) */
    Optional<ShopDeposit> findByIdForUpdate(Long id);

    /** 입금일 [from, to) 목록 최신순 */
    ShopDepositPage findByReceivedOn(Long brandId, LocalDate from, LocalDate to, int page, int size);

    /** 입금일 [from, to) 정상 입금 합 */
    long sumActiveAmount(Long brandId, LocalDate from, LocalDate to);

    /** 주문별 유효 배분 합(배분 없는 주문은 빠진다) */
    Map<Long, Long> allocatedByOrder(Collection<Long> orderIds);

    /** 주문에 걸린 배분 전부(무효 포함) 최신순 */
    List<OrderAllocation> allocationsOfOrder(Long orderId);

    /** 미수가 남은 주문(AI flower 제외), 접수 오래된 순. customerId 가 있으면 그 고객 주문만 */
    ReceivablePage findReceivables(Long brandId, Long customerId, int page, int size);

    /** 고객의 입금 전부(취소 포함) 입금일 순 */
    List<ShopDeposit> findByCustomer(Long brandId, Long customerId);
}
