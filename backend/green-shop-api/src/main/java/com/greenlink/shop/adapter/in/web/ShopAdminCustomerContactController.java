package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.CustomerContactRequest;
import com.greenlink.shop.adapter.in.web.dto.CustomerContactResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.customer.usecase.ShopCustomerContactUseCase;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** shop-admin 고객 연락처(#1142). 권한은 고객 관리와 같다(브랜드 접근 규칙) */
@RestController
@RequestMapping("/api/brands/{brandId}/customers/{customerId}/contacts")
public class ShopAdminCustomerContactController {

    private final ShopCustomerContactUseCase contactUseCase;

    public ShopAdminCustomerContactController(ShopCustomerContactUseCase contactUseCase) {
        this.contactUseCase = contactUseCase;
    }

    @GetMapping
    public List<CustomerContactResponse> list(@PathVariable Long brandId, @PathVariable Long customerId,
                                              @AuthenticationPrincipal ShopPrincipal principal) {
        return contactUseCase.list(principal.toActor(), brandId, customerId).stream()
            .map(CustomerContactResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerContactResponse add(@PathVariable Long brandId, @PathVariable Long customerId,
                                       @Valid @RequestBody CustomerContactRequest request,
                                       @AuthenticationPrincipal ShopPrincipal principal) {
        return CustomerContactResponse.from(
            contactUseCase.add(principal.toActor(), brandId, customerId, request.toCommand()));
    }

    @PutMapping("/{contactId}")
    public CustomerContactResponse update(@PathVariable Long brandId, @PathVariable Long customerId,
                                          @PathVariable Long contactId,
                                          @Valid @RequestBody CustomerContactRequest request,
                                          @AuthenticationPrincipal ShopPrincipal principal) {
        return CustomerContactResponse.from(
            contactUseCase.update(principal.toActor(), brandId, customerId, contactId, request.toCommand()));
    }

    @DeleteMapping("/{contactId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long brandId, @PathVariable Long customerId, @PathVariable Long contactId,
                       @AuthenticationPrincipal ShopPrincipal principal) {
        contactUseCase.delete(principal.toActor(), brandId, customerId, contactId);
    }
}
