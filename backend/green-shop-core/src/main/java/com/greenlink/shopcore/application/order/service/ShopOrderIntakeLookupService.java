package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.customer.service.CustomerSenderQuery;
import com.greenlink.shopcore.domain.order.model.OrdererRecord;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.dto.IntakeCustomerContext;
import com.greenlink.shopcore.application.order.dto.IntakeCustomerOption;
import com.greenlink.shopcore.application.order.dto.IntakeOwnProductOption;
import com.greenlink.shopcore.application.ownproduct.port.ProductPhotoStorage;
import com.greenlink.shopcore.application.order.dto.IntakeProductOption;
import com.greenlink.shopcore.application.order.usecase.ShopOrderIntakeLookupUseCase;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.RecentPrices;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductFilter;
import com.greenlink.shopcore.domain.ownproduct.port.OwnProductRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
public class ShopOrderIntakeLookupService implements ShopOrderIntakeLookupUseCase {

    static final int CUSTOMER_LIMIT = 10;
    static final int PRODUCT_LIMIT = 30;
    static final int RECENT_ORDERS = 10;
    /** 최근 판매가를 찾는 범위 */
    static final int PRICE_SCAN_ORDERS = 50;
    private static final int KEYWORD_MIN = 2;
    private static final int KEYWORD_MAX = 50;

    private final BrandAccessUseCase brandAccess;
    private final ShopCustomerRepository customerRepository;
    private final BrandSaleSettingRepository saleSettingRepository;
    private final ShopOrderRepository orderRepository;
    private final ProductPhotoStorage photoStorage;
    private final CustomerSenderQuery senderQuery;
    private final OwnProductRepository ownProductRepository;

    public ShopOrderIntakeLookupService(BrandAccessUseCase brandAccess, ShopCustomerRepository customerRepository,
                                        BrandSaleSettingRepository saleSettingRepository,
                                        ShopOrderRepository orderRepository,
                                        OwnProductRepository ownProductRepository,
                                        ProductPhotoStorage photoStorage, CustomerSenderQuery senderQuery) {
        this.senderQuery = senderQuery;
        this.brandAccess = brandAccess;
        this.photoStorage = photoStorage;
        this.ownProductRepository = ownProductRepository;
        this.orderRepository = orderRepository;
        this.customerRepository = customerRepository;
        this.saleSettingRepository = saleSettingRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<IntakeCustomerOption> customers(ManagementActor actor, Long brandId, String keyword) {
        requireAccess(actor, brandId);
        String kw = trim(keyword);
        if (kw.length() < KEYWORD_MIN) {
            return List.of();
        }
        return customerRepository.search(brandId, kw, null, 0, CUSTOMER_LIMIT).items().stream()
            .filter(c -> c.getWithdrawnAt() == null)
            .map(c -> new IntakeCustomerOption(c.getId(), c.getName(), c.getPhone(), c.getType().name(),
                c.getLastOrderAt(), c.getProfile().segment().name(), c.getProfile().companyName()))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<IntakeProductOption> products(ManagementActor actor, Long brandId, String keyword) {
        requireAccess(actor, brandId);
        String kw = trim(keyword).toLowerCase(Locale.ROOT);
        return saleSettingRepository.findAllByBrandId(brandId).stream()
            .filter(s -> s.isOnurimEnabled() && !s.isOnurimDeleted())
            .filter(s -> kw.isEmpty() || contains(s.getName(), kw) || contains(s.getCategory(), kw)
                || contains(s.getVendorName(), kw))
            .sorted(Comparator.comparing((BrandSaleSetting s) -> !s.isDisplayYn())
                .thenComparing(BrandSaleSetting::getName, Comparator.nullsLast(Comparator.naturalOrder())))
            .limit(PRODUCT_LIMIT)
            .map(s -> new IntakeProductOption(s.getId(), s.getName(), s.getCategory(), s.getVendorName(),
                s.getSalePrice(), s.getOnurimPrice(), s.isDisplayYn()))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<IntakeOwnProductOption> ownProducts(ManagementActor actor, Long brandId, String keyword) {
        requireAccess(actor, brandId);
        String kw = trim(keyword);
        return ownProductRepository.search(brandId, new OwnProductFilter(null, null, true, kw.isEmpty() ? null : kw),
                0, PRODUCT_LIMIT).items().stream()
            .map(p -> new IntakeOwnProductOption(p.getId(), p.getCode(), p.getName(), p.getCategory().label(),
                p.getSpec(), p.getSalePrice(), photoStorage.urlOf(p.getPhotoKey())))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public IntakeCustomerContext customerContext(ManagementActor actor, Long brandId, Long customerId) {
        requireAccess(actor, brandId);
        ShopCustomer c = customerRepository.findByIdAndBrandId(customerId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND));
        List<ShopOrder> orders = orderRepository.findRecentByCustomer(brandId, customerId, PRICE_SCAN_ORDERS);
        List<IntakeCustomerContext.RecentOrder> recent = orders.stream().limit(RECENT_ORDERS)
            .map(o -> new IntakeCustomerContext.RecentOrder(o.getId(), o.getOrderNo(), o.getCreatedAt(),
                o.getDetails().deliveryAt(), itemSummary(o), o.getTotalAmount(), o.getStatus().name(),
                o.getOrderStatus() == null ? null : o.getOrderStatus().name()))
            .toList();
        // 주문자 추천(#1142): 이미 읽은 최근 주문의 주문자 + 등록 연락처
        List<OrdererRecord> orderers = orders.stream()
            .map(o -> new OrdererRecord(o.getDetails().ordererName(), o.getDetails().ordererPhone(), o.getCreatedAt()))
            .toList();
        return new IntakeCustomerContext(c.getId(), c.getName(), c.getProfile().segment().name(), c.getProfile().companyName(),
            c.getProfile().paymentTerms(), c.getMemo(), recent, RecentPrices.of(orders),
            senderQuery.forCustomer(c, orderers), c.getProfile().cashReceiptType(), c.getProfile().cashReceiptNumber());
    }

    private static String itemSummary(ShopOrder o) {
        if (o.getItems().isEmpty()) {
            return "";
        }
        String first = o.getItems().get(0).getName();
        return o.getItems().size() == 1 ? first : first + " 외 " + (o.getItems().size() - 1) + "건";
    }

    private void requireAccess(ManagementActor actor, Long brandId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
    }

    private static String trim(String keyword) {
        String kw = keyword == null ? "" : keyword.trim();
        return kw.length() > KEYWORD_MAX ? kw.substring(0, KEYWORD_MAX) : kw;
    }

    private static boolean contains(String value, String kw) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(kw);
    }
}
