package com.greenlink.shopcore.domain.print;

import com.greenlink.shopcore.domain.print.model.PrintDocType;
import com.greenlink.shopcore.domain.print.model.PrintLog;
import com.greenlink.shopcore.domain.print.model.PrintStatus;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 출력 기록 상태(#1125, T-034) — 허용·거부 */
class PrintLogTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 11, 15, 0);

    private static PrintLog requested() {
        return PrintLog.request(1L, 5L, PrintDocType.DELIVERY_RECEIPT, 10L, "김직원", NOW, "  ", false, "왼", "오",
            null, false);
    }

    private static void assertCode(Runnable r, ShopErrorCode code) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    void 요청으로_만들고_양식_버전을_남긴다() {
        PrintLog p = requested();
        assertThat(p.getStatus()).isEqualTo(PrintStatus.REQUESTED);
        assertThat(p.getTemplateVersion()).isEqualTo("delivery-receipt-v1");
        assertThat(p.getReprintReason()).isNull();
        assertThat(p.getResolvedAt()).isNull();
    }

    @Test
    void 요청한_사람이_인쇄_확인_또는_취소한다() {
        PrintLog printed = requested();
        printed.resolve(true, 10L, false, NOW.plusMinutes(1));
        assertThat(printed.getStatus()).isEqualTo(PrintStatus.PRINTED);
        assertThat(printed.getResolvedAt()).isEqualTo(NOW.plusMinutes(1));

        PrintLog cancelled = requested();
        cancelled.resolve(false, 10L, false, NOW.plusMinutes(1));
        assertThat(cancelled.getStatus()).isEqualTo(PrintStatus.CANCELLED);
    }

    @Test
    void 이미_정한_기록은_다시_바꿀_수_없다() {
        PrintLog p = requested();
        p.resolve(false, 10L, false, NOW);
        assertCode(() -> p.resolve(true, 10L, false, NOW), ShopErrorCode.PRINT_ALREADY_RESOLVED);
    }

    @Test
    void 다른_관리자는_거부하고_슈퍼관리자는_허용한다() {
        PrintLog p = requested();
        assertCode(() -> p.resolve(true, 11L, false, NOW), ShopErrorCode.PRINT_NOT_REQUESTER);
        p.resolve(true, 1L, true, NOW);
        assertThat(p.getStatus()).isEqualTo(PrintStatus.PRINTED);
    }

    @Test
    void 재출력_사유는_100자까지() {
        assertThat(PrintLog.normalizeReason(" 잉크 번짐 ")).isEqualTo("잉크 번짐");
        assertCode(() -> PrintLog.normalizeReason("가".repeat(101)), ShopErrorCode.PRINT_INVALID);
    }
}
