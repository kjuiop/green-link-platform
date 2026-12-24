package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.brand.dto.BusinessInfoCommand;
import com.greenlink.shopcore.application.brand.usecase.BrandBusinessInfoUseCase;
import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/** 브랜드 사업체 정보(#1121) — 청구서 공급자 칸. '브랜드 관리' 메뉴 권한 */
@RestController
@RequestMapping("/api/brands/{brandId}/business-info")
public class BrandBusinessInfoController {

    private final BrandBusinessInfoUseCase useCase;

    public BrandBusinessInfoController(BrandBusinessInfoUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping
    public Response get(@PathVariable Long brandId, @AuthenticationPrincipal ShopPrincipal principal) {
        return Response.from(useCase.get(principal.toActor(), brandId));
    }

    @PutMapping
    public Response update(@PathVariable Long brandId, @RequestBody BusinessInfoCommand request,
                           @AuthenticationPrincipal ShopPrincipal principal) {
        return Response.from(useCase.update(principal.toActor(), brandId, request));
    }

    public record Response(Long brandId, String businessName, String ownerName, String bizNo, String address,
                           String phone, String bankName, String bankAccount, String accountHolder,
                           LocalDateTime updatedAt, boolean empty) {
        public static Response from(BrandBusinessInfo i) {
            return new Response(i.brandId(), i.businessName(), i.ownerName(), i.bizNo(), i.address(), i.phone(),
                i.bankName(), i.bankAccount(), i.accountHolder(), i.updatedAt(), i.isEmpty());
        }
    }
}
