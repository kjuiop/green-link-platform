package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.shopservice.dto.PlaceShopOrderCommand;
import com.greenlink.core.application.shopservice.dto.ShopOrderResult;
import com.greenlink.core.application.shopservice.usecase.PlaceShopOrderUseCase;
import com.greenlink.core.domain.order.model.Order;
import com.greenlink.core.domain.order.port.OrderRepository;
import com.greenlink.core.domain.shopservice.model.ShopOrderLink;
import com.greenlink.core.domain.shopservice.port.ShopOrderLinkRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.order.OrderErrorCode;
import com.greenlink.core.global.exception.shopservice.ShopServiceErrorCode;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * 트랜잭션 밖에서 externalRef 멱등성을 처리한다. 동시 요청이 unique 제약에 걸리면
 * 쓰기 트랜잭션은 통째로 롤백되고, 먼저 커밋된 주문을 그대로 돌려준다.
 */
@Service
public class ShopOrderFacade implements PlaceShopOrderUseCase {

    private final ShopOrderWriter writer;
    private final ShopOrderLinkRepository linkRepository;
    private final OrderRepository orderRepository;

    public ShopOrderFacade(ShopOrderWriter writer, ShopOrderLinkRepository linkRepository,
                           OrderRepository orderRepository) {
        this.writer = writer;
        this.linkRepository = linkRepository;
        this.orderRepository = orderRepository;
    }

    @Override
    public ShopOrderResult place(PlaceShopOrderCommand cmd) {
        return linkRepository.findByExternalRef(cmd.externalRef())
                .map(link -> existing(link, cmd))
                .orElseGet(() -> create(cmd));
    }

    private ShopOrderResult create(PlaceShopOrderCommand cmd) {
        try {
            return writer.create(cmd);
        } catch (DataIntegrityViolationException e) {
            return linkRepository.findByExternalRef(cmd.externalRef())
                    .map(link -> existing(link, cmd))
                    .orElseThrow(() -> e);
        }
    }

    private ShopOrderResult existing(ShopOrderLink link, PlaceShopOrderCommand cmd) {
        if (!Objects.equals(link.getOrderingCompanyId(), cmd.orderingCompanyId())) {
            throw new BusinessException(ShopServiceErrorCode.EXTERNAL_REF_CONFLICT);
        }
        Order order = orderRepository.findById(link.getOrderId())
                .orElseThrow(() -> new BusinessException(OrderErrorCode.ORDER_NOT_FOUND));
        return new ShopOrderResult(order.getId(), order.getOrderNumber(), order.getStatus().name(),
                order.getTotalAmount(), true);
    }
}
