package com.greenlink.shopcore.domain.deposit;

import com.greenlink.shopcore.domain.deposit.model.DepositAllocation;
import com.greenlink.shopcore.domain.deposit.model.DepositMethod;
import com.greenlink.shopcore.domain.deposit.model.DepositStatus;
import com.greenlink.shopcore.domain.deposit.model.ShopDeposit;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShopDepositTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 11, 9, 0);
    private static final LocalDate TODAY = NOW.toLocalDate();

    private static ShopDeposit deposit(long amount) {
        return ShopDeposit.register(1L, 7L, 3L, TODAY, DepositMethod.TRANSFER, amount, " 홍길동 ", "  ", 5L, "직원", NOW);
    }

    /** 저장된 입금(배분 id 있음) */
    private static ShopDeposit saved(long amount, DepositStatus status, DepositAllocation... allocations) {
        return ShopDeposit.restore(9L, 1L, 7L, 3L, TODAY, DepositMethod.TRANSFER, amount, null, null, 5L, "직원", status,
            null, null, NOW, List.of(allocations));
    }

    private static void assertCode(Runnable r, ShopErrorCode code) {
        assertThatThrownBy(r::run).isInstanceOf(ShopBusinessException.class)
            .satisfies(e -> assertThat(((ShopBusinessException) e).getErrorCode()).isEqualTo(code));
    }

    @Test
    void 등록하면_정상이고_전액_미배분() {
        ShopDeposit d = deposit(200000);

        assertThat(d.getStatus()).isEqualTo(DepositStatus.ACTIVE);
        assertThat(d.getDepositorName()).isEqualTo("홍길동");
        assertThat(d.getMemo()).isNull();
        assertThat(d.allocatedAmount()).isZero();
        assertThat(d.unallocatedAmount()).isEqualTo(200000);
    }

    @Test
    void 금액_0원_1억_초과_미래_입금일_수단_없음은_거부() {
        assertCode(() -> deposit(0), ShopErrorCode.DEPOSIT_INVALID);
        assertCode(() -> deposit(100_000_001L), ShopErrorCode.DEPOSIT_INVALID);
        assertCode(() -> ShopDeposit.register(1L, 7L, null, TODAY.plusDays(1), DepositMethod.CASH, 1000, null, null,
            5L, null, NOW), ShopErrorCode.DEPOSIT_INVALID);
        assertCode(() -> ShopDeposit.register(1L, 7L, null, TODAY, null, 1000, null, null, 5L, null, NOW),
            ShopErrorCode.DEPOSIT_INVALID);
        assertCode(() -> ShopDeposit.register(1L, 7L, null, TODAY, DepositMethod.CASH, 1000, "가".repeat(51), null,
            5L, null, NOW), ShopErrorCode.DEPOSIT_INVALID);
    }

    @Test
    void 여러_주문에_나눠_배분하고_남은_돈은_미배분() {
        ShopDeposit d = deposit(200000);

        d.allocate(5L, 60000, NOW);
        d.allocate(6L, 50000, NOW);

        assertThat(d.allocatedAmount()).isEqualTo(110000);
        assertThat(d.unallocatedAmount()).isEqualTo(90000);
        assertThat(d.getAllocations()).extracting(DepositAllocation::orderId).containsExactly(5L, 6L);
    }

    @Test
    void 미배분보다_많이_배분하거나_0원_배분은_거부() {
        ShopDeposit d = deposit(100000);
        d.allocate(5L, 70000, NOW);

        assertCode(() -> d.allocate(6L, 30001, NOW), ShopErrorCode.DEPOSIT_EXCEEDS_AMOUNT);
        assertCode(() -> d.allocate(6L, 0, NOW), ShopErrorCode.DEPOSIT_ALLOCATION_INVALID);
        assertCode(() -> d.allocate(null, 1000, NOW), ShopErrorCode.DEPOSIT_ALLOCATION_INVALID);
        d.allocate(6L, 30000, NOW);   // 딱 맞게는 된다
        assertThat(d.unallocatedAmount()).isZero();
    }

    @Test
    void 배분을_해제하면_다시_미배분이_되고_기록은_남는다() {
        ShopDeposit d = saved(100000, DepositStatus.ACTIVE, new DepositAllocation(21L, 9L, 5L, 70000, NOW, null));

        DepositAllocation released = d.release(21L, NOW.plusHours(1));

        assertThat(released.releasedAt()).isEqualTo(NOW.plusHours(1));
        assertThat(d.getAllocations()).hasSize(1);
        assertThat(d.unallocatedAmount()).isEqualTo(100000);
        d.allocate(6L, 100000, NOW.plusHours(1));   // 해제한 돈을 다른 주문에
        assertThat(d.allocatedAmount()).isEqualTo(100000);
    }

    @Test
    void 이미_해제했거나_없는_배분_해제는_거부() {
        ShopDeposit d = saved(100000, DepositStatus.ACTIVE, new DepositAllocation(21L, 9L, 5L, 70000, NOW, NOW));

        assertCode(() -> d.release(21L, NOW), ShopErrorCode.DEPOSIT_ALLOCATION_NOT_FOUND);
        assertCode(() -> d.release(99L, NOW), ShopErrorCode.DEPOSIT_ALLOCATION_NOT_FOUND);
    }

    @Test
    void 취소하면_배분이_모두_무효가_되고_사유가_남는다() {
        ShopDeposit d = saved(100000, DepositStatus.ACTIVE, new DepositAllocation(21L, 9L, 5L, 70000, NOW, null));

        d.cancel(" 잘못 등록 ", NOW);

        assertThat(d.getStatus()).isEqualTo(DepositStatus.CANCELLED);
        assertThat(d.getCancelReason()).isEqualTo("잘못 등록");
        assertThat(d.getCancelledAt()).isEqualTo(NOW);
        assertThat(d.allocatedAmount()).isZero();
        assertThat(d.unallocatedAmount()).isZero();
        assertThat(d.getAllocations()).hasSize(1);   // 지우지 않는다
    }

    @Test
    void 사유_없는_취소와_취소된_입금의_배분_해제_재취소는_거부() {
        ShopDeposit d = saved(100000, DepositStatus.ACTIVE, new DepositAllocation(21L, 9L, 5L, 70000, NOW, null));
        assertCode(() -> d.cancel(" ", NOW), ShopErrorCode.DEPOSIT_CANCEL_REASON_REQUIRED);
        assertCode(() -> d.cancel("가".repeat(201), NOW), ShopErrorCode.DEPOSIT_CANCEL_REASON_REQUIRED);

        d.cancel("중복", NOW);

        assertCode(() -> d.allocate(6L, 1000, NOW), ShopErrorCode.DEPOSIT_CANCELLED);
        assertCode(() -> d.release(21L, NOW), ShopErrorCode.DEPOSIT_CANCELLED);
        assertCode(() -> d.cancel("또", NOW), ShopErrorCode.DEPOSIT_CANCELLED);
    }
}
