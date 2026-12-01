package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.shopservice.dto.ShopOrderStatusResult;
import com.greenlink.core.application.shopservice.usecase.GetShopOrderStatusUseCase;
import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.company.port.CompanyRepository;
import com.greenlink.core.domain.order.model.Order;
import com.greenlink.core.domain.order.port.OrderRepository;
import com.greenlink.core.domain.shopservice.model.ShopOrderLink;
import com.greenlink.core.domain.shopservice.port.ShopOrderLinkRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.shopservice.ShopServiceErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ShopOrderStatusService implements GetShopOrderStatusUseCase {

    private final ShopOrderLinkRepository linkRepository;
    private final OrderRepository orderRepository;
    private final CompanyRepository companyRepository;
    private final ShopOrderingCompanyAllowlist allowlist;

    public ShopOrderStatusService(ShopOrderLinkRepository linkRepository, OrderRepository orderRepository,
                                  CompanyRepository companyRepository, ShopOrderingCompanyAllowlist allowlist) {
        this.linkRepository = linkRepository;
        this.orderRepository = orderRepository;
        this.companyRepository = companyRepository;
        this.allowlist = allowlist;
    }

    @Override
    public ShopOrderStatusResult getStatus(String externalRef) {
        ShopOrderLink link = linkRepository.findByExternalRef(externalRef)
                .filter(l -> allowlist.contains(l.getOrderingCompanyId()))
                .orElseThrow(() -> new BusinessException(ShopServiceErrorCode.ORDER_NOT_FOUND));
        Order order = orderRepository.findById(link.getOrderId())
                .orElseThrow(() -> new BusinessException(ShopServiceErrorCode.ORDER_NOT_FOUND));

        String vendorName = order.getVendorCompanyId() == null ? null
                : companyRepository.findById(order.getVendorCompanyId()).map(Company::getCompanyName).orElse(null);

        return new ShopOrderStatusResult(order.getId(), order.getOrderNumber(), order.getStatus().name(),
                order.getTotalAmount(), vendorName, order.getAcceptedAt(), order.getCompletedAt());
    }
}
