package com.greenlink.core.application.order.service;

import com.greenlink.core.application.order.dto.CreateOrderCommand;
import com.greenlink.core.application.order.dto.OrderSource;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 발주 등록은 주문·상품·이력을 한 트랜잭션으로 저장해야 한다.
 * 출처 없는 발주(createOrder(cmd))가 인터페이스 default 메서드로만 있으면 자기 호출이라
 * 트랜잭션 없이 돌아 운영에서 상품 저장이 실패했다(#1053).
 */
class OrderServiceTransactionTest {

    @Test
    void 출처_없는_발주_등록도_OrderService_에서_쓰기_트랜잭션으로_시작한다() throws NoSuchMethodException {
        Method m = OrderService.class.getDeclaredMethod("createOrder", CreateOrderCommand.class);
        assertWriteTransaction(m);
    }

    @Test
    void 출처_있는_발주_등록은_쓰기_트랜잭션() throws NoSuchMethodException {
        Method m = OrderService.class.getDeclaredMethod("createOrder", CreateOrderCommand.class, OrderSource.class);
        assertWriteTransaction(m);
    }

    private static void assertWriteTransaction(Method m) {
        Transactional tx = m.getAnnotation(Transactional.class);
        assertThat(tx).as(m + " 에 @Transactional").isNotNull();
        assertThat(tx.readOnly()).as("쓰기 트랜잭션").isFalse();
    }
}
