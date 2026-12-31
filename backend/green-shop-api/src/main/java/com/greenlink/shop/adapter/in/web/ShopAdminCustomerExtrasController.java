package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.customer.usecase.ShopCustomerExtrasUseCase;
import com.greenlink.shopcore.domain.customer.model.CustomerExtras;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** 고객 추가 정보(#1220). 권한은 고객 관리와 같다(브랜드 접근 규칙) */
@RestController
@RequestMapping("/api/brands/{brandId}/customers/{customerId}/extras")
public class ShopAdminCustomerExtrasController {

    private final ShopCustomerExtrasUseCase extrasUseCase;

    public ShopAdminCustomerExtrasController(ShopCustomerExtrasUseCase extrasUseCase) {
        this.extrasUseCase = extrasUseCase;
    }

    @SuppressWarnings("java:S107")
    public record ExtrasBody(String legacyNo, String groupCode, String ceoName, String department, String jobTitle,
                             String tel, String workPostalCode, String workAddress, String homePostalCode,
                             String homeAddress, String orderer, LocalDate birthDate, LocalDate anniversary,
                             String bizName, LocalDate legacyRegisteredOn, Integer legacyOrderCount,
                             List<String> senderNames) {

        static ExtrasBody from(CustomerExtras x) {
            return new ExtrasBody(x.legacyNo(), x.groupCode(), x.ceoName(), x.department(), x.jobTitle(), x.tel(),
                x.workPostalCode(), x.workAddress(), x.homePostalCode(), x.homeAddress(), x.orderer(), x.birthDate(),
                x.anniversary(), x.bizName(), x.legacyRegisteredOn(), x.legacyOrderCount(), x.senderNames());
        }

        CustomerExtras toDomain() {
            return new CustomerExtras(legacyNo, groupCode, ceoName, department, jobTitle, tel, workPostalCode,
                workAddress, homePostalCode, homeAddress, orderer, birthDate, anniversary, bizName, legacyRegisteredOn,
                legacyOrderCount, senderNames);
        }
    }

    @GetMapping
    public ExtrasBody get(@PathVariable Long brandId, @PathVariable Long customerId,
                          @AuthenticationPrincipal ShopPrincipal principal) {
        return ExtrasBody.from(extrasUseCase.get(principal.toActor(), brandId, customerId));
    }

    @PutMapping
    public ExtrasBody update(@PathVariable Long brandId, @PathVariable Long customerId, @RequestBody ExtrasBody body,
                             @AuthenticationPrincipal ShopPrincipal principal) {
        return ExtrasBody.from(extrasUseCase.update(principal.toActor(), brandId, customerId, body.toDomain()));
    }
}
