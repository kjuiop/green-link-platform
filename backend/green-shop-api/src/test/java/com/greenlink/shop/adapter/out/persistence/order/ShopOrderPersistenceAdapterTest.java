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
}
