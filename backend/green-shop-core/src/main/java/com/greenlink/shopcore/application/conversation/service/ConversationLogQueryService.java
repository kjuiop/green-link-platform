package com.greenlink.shopcore.application.conversation.service;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.conversation.usecase.ConversationLogQueryUseCase;
import com.greenlink.shopcore.domain.conversation.model.ConversationLog;
import com.greenlink.shopcore.domain.conversation.model.ConversationSummaryPage;
import com.greenlink.shopcore.domain.conversation.port.ConversationLogRepository;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Pattern;

@Service
public class ConversationLogQueryService implements ConversationLogQueryUseCase {

    private static final int MAX_SIZE = 50;
    static final int MAX_LINES = 500;
    /** 고객 대화를 찾을 때 보는 최근 주문 수 */
    static final int CUSTOMER_ORDERS = 100;
    private static final Pattern UUID = Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");

    private final ConversationLogRepository repository;
    private final ShopCustomerRepository customerRepository;
    private final ShopOrderRepository orderRepository;
    private final BrandAccessUseCase brandAccess;

    public ConversationLogQueryService(ConversationLogRepository repository, ShopCustomerRepository customerRepository,
                                       ShopOrderRepository orderRepository, BrandAccessUseCase brandAccess) {
        this.repository = repository;
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
        this.brandAccess = brandAccess;
    }

    @Override
    public ConversationSummaryPage listForCustomer(ManagementActor actor, Long brandId, Long customerId, int page,
                                                   int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        List<String> orderNos = customerOrderNos(actor, brandId, customerId);
        if (orderNos.isEmpty()) {
            return ConversationSummaryPage.empty(safePage, safeSize);
        }
        return repository.searchByOrderNos(brandId, orderNos, safePage, safeSize);
    }

    @Override
    public List<ConversationLog> getForCustomer(ManagementActor actor, Long brandId, Long customerId,
                                                String conversationId) {
        List<String> orderNos = customerOrderNos(actor, brandId, customerId);
        if (conversationId == null || !UUID.matcher(conversationId).matches() || orderNos.isEmpty()
            || !repository.containsOrder(brandId, conversationId, orderNos)) {
            throw new ShopBusinessException(ShopErrorCode.CONVERSATION_NOT_FOUND);
        }
        return repository.findConversation(brandId, conversationId, MAX_LINES);
    }

    private List<String> customerOrderNos(ManagementActor actor, Long brandId, Long customerId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        customerRepository.findByIdAndBrandId(customerId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND));
        return orderRepository.findRecentByCustomer(brandId, customerId, CUSTOMER_ORDERS).stream()
            .map(ShopOrder::getOrderNo).toList();
    }
}
