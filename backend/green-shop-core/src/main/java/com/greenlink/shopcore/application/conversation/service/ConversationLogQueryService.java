package com.greenlink.shopcore.application.conversation.service;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.conversation.usecase.ConversationLogQueryUseCase;
import com.greenlink.shopcore.domain.conversation.model.ConversationLog;
import com.greenlink.shopcore.domain.conversation.model.ConversationSearch;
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

    private static final int MAX_SIZE = 100;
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
    public ConversationSummaryPage list(ManagementActor actor, Long brandId, String keyword, Long customerId,
                                        boolean problemsOnly, int page, int size) {
        requireAccess(actor, brandId);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        List<String> orderNos = null;
        if (customerId != null) {
            customerRepository.findByIdAndBrandId(customerId, brandId)
                .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND));
            orderNos = orderRepository.findRecentByCustomer(brandId, customerId, CUSTOMER_ORDERS).stream()
                .map(ShopOrder::getOrderNo).toList();
            if (orderNos.isEmpty()) {
                return ConversationSummaryPage.empty(safePage, safeSize);
            }
        }
        String kw = keyword == null || keyword.isBlank() ? null : keyword.trim();
        return repository.searchConversations(brandId, new ConversationSearch(kw, orderNos, problemsOnly), safePage,
            safeSize);
    }

    @Override
    public List<ConversationLog> get(ManagementActor actor, Long brandId, String conversationId) {
        requireAccess(actor, brandId);
        if (conversationId == null || !UUID.matcher(conversationId).matches()) {
            throw new ShopBusinessException(ShopErrorCode.CONVERSATION_NOT_FOUND);
        }
        List<ConversationLog> lines = repository.findConversation(brandId, conversationId, MAX_LINES);
        if (lines.isEmpty()) {
            throw new ShopBusinessException(ShopErrorCode.CONVERSATION_NOT_FOUND);
        }
        return lines;
    }

    private void requireAccess(ManagementActor actor, Long brandId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
    }
}
