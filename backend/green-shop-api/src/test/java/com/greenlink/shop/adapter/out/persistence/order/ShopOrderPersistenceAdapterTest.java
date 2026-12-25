package com.greenlink.shop.adapter.out.persistence.order;

import com.greenlink.shopcore.domain.order.model.ShopOrder;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** #1127: 저장 결과에 flush 뒤 올라간 버전이 실려야 한다 — save 만 하면 flush 전 버전이 응답에 나간다 */
class ShopOrderPersistenceAdapterTest {

    private final ShopOrderJpaRepository jpaRepository = mock(ShopOrderJpaRepository.class);
    private final ShopOrderPersistenceAdapter adapter =
        new ShopOrderPersistenceAdapter(jpaRepository, mock(EntityManager.class));

    @Test
    void 기존_주문은_즉시_flush_해서_올라간_버전을_돌려준다() {
        ShopOrder order = mock(ShopOrder.class);
        when(order.getId()).thenReturn(7L);
        ShopOrderJpaEntity entity = mock(ShopOrderJpaEntity.class);
        when(jpaRepository.findById(7L)).thenReturn(Optional.of(entity));
        ShopOrder flushed = mock(ShopOrder.class);
        when(flushed.getVersion()).thenReturn(1L);
        when(jpaRepository.saveAndFlush(entity)).thenReturn(entity);
        when(entity.toDomain()).thenReturn(flushed);

        ShopOrder result = adapter.save(order);

        verify(entity).apply(order);
        verify(jpaRepository).saveAndFlush(entity);
        verify(jpaRepository, never()).save(any());
        assertThat(result.getVersion()).isEqualTo(1L);
    }

    private static ShopOrder linkedOrder() {
        java.time.LocalDateTime now = java.time.LocalDateTime.of(2026, 12, 25, 10, 0);
        var d = new com.greenlink.shopcore.domain.order.model.ShopOrderDetails("한빛건설", "025551234", "김현우", null,
            null, "3호실", now.plusHours(4), "한빛건설 임직원 일동", "삼가 고인의 명복을 빕니다", "서울성모병원 장례식장",
            "서울", "서초구", "FUNERAL", null);
        return ShopOrder.restore(5L, 3L, "S-20261225-AAA111", 1L, 7L,
                com.greenlink.shopcore.domain.order.model.ShopOrderStatus.NOT_DISPATCHED, d, 70000L, null, now,
                java.util.List.of(com.greenlink.shopcore.domain.order.model.ShopOrderItem.direct("근조", "대", 1, 70000L)))
            .withCustomer(40L);
    }

    @Test
    void 연결_해제만_한_주문도_고객_null_을_반영한다() {
        // #1144: 다른 변경 없이 연결만 해제하면 revised 가 아니어도 customer_id 를 비운다
        ShopOrderJpaEntity entity = ShopOrderJpaEntity.from(linkedOrder());

        entity.apply(linkedOrder().unlinkCustomer());

        assertThat(entity.toDomain().getCustomerId()).isNull();
    }

    @Test
    void 고객_기능_전_주문의_null_고객은_덮어쓰지_않는다() {
        ShopOrderJpaEntity entity = ShopOrderJpaEntity.from(linkedOrder());

        entity.apply(linkedOrder().withCustomer(null));

        assertThat(entity.toDomain().getCustomerId()).isEqualTo(40L);
    }

    @Test
    void 배송시간_형식과_현금영수증을_저장하고_복원한다() {
        var in = new com.greenlink.shopcore.domain.order.model.ShopOrderIntake(
            com.greenlink.shopcore.domain.order.model.OrderChannel.PHONE, 10L, "김직원", null, null, null, null,
            com.greenlink.shopcore.domain.order.model.PaymentTerms.CASH_RECEIPT, 0, null, null,
            com.greenlink.shopcore.domain.order.model.DeliveryTimeType.CUSTOM, "오후 3시 전 도착",
            com.greenlink.shopcore.domain.customer.model.CashReceiptType.INCOME_DEDUCTION, "01012345678");
        ShopOrder order = linkedOrder().withIntake(in,
            com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus.RECEIVED, null, null);

        var restored = ShopOrderJpaEntity.from(order).toDomain().getIntake();

        assertThat(restored.deliveryTimeType()).isEqualTo(com.greenlink.shopcore.domain.order.model.DeliveryTimeType.CUSTOM);
        assertThat(restored.deliveryTimeCustom()).isEqualTo("오후 3시 전 도착");
        assertThat(restored.cashReceiptType())
            .isEqualTo(com.greenlink.shopcore.domain.customer.model.CashReceiptType.INCOME_DEDUCTION);
        assertThat(restored.cashReceiptNumber()).isEqualTo("01012345678");
    }

    @Test
    void 형식이_없는_이전_주문은_까지로_읽는다() {
        var restored = ShopOrderJpaEntity.from(linkedOrder()).toDomain().getIntake();

        assertThat(restored.deliveryTimeType()).isNull();
        assertThat(restored.timeType()).isEqualTo(com.greenlink.shopcore.domain.order.model.DeliveryTimeType.BY);
    }
}
