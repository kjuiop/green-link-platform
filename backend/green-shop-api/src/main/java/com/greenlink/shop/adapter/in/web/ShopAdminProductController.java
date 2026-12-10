package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.OwnProductActiveRequest;
import com.greenlink.shop.adapter.in.web.dto.OwnProductRequest;
import com.greenlink.shop.adapter.in.web.dto.OwnProductResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.ownproduct.usecase.OwnProductManagementUseCase;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductCategory;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductFilter;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 자체 상품 관리(#1099) — 메뉴 "상품 관리"(/products). 운영에서 메뉴별 API 권한을 켤 때
 * /api/brands/{@literal *}/products/** 를 그 메뉴에 등록해야 한다. 주문 팝업 조회는 주문 관리 아래(/orders/intake/own-products).
 */
@RestController
@RequestMapping("/api/brands/{brandId}/products")
public class ShopAdminProductController {

    private final OwnProductManagementUseCase useCase;

    public ShopAdminProductController(OwnProductManagementUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping
    public OwnProductResponse.ListResponse list(@PathVariable Long brandId,
                                                @RequestParam(required = false) OwnProductCategory category,
                                                @RequestParam(required = false) Integer priceBand,
                                                @RequestParam(required = false) Boolean active,
                                                @RequestParam(required = false) String keyword,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "50") int size,
                                                @AuthenticationPrincipal ShopPrincipal principal) {
        return OwnProductResponse.ListResponse.from(useCase.list(principal.toActor(), brandId,
            new OwnProductFilter(category, priceBand, active, keyword), page, size));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OwnProductResponse create(@PathVariable Long brandId, @RequestBody OwnProductRequest request,
                                     @AuthenticationPrincipal ShopPrincipal principal) {
        return OwnProductResponse.from(useCase.create(principal.toActor(), brandId, request.toFields()));
    }

    @PutMapping("/{productId}")
    public OwnProductResponse update(@PathVariable Long brandId, @PathVariable Long productId,
                                     @RequestBody OwnProductRequest request,
                                     @AuthenticationPrincipal ShopPrincipal principal) {
        return OwnProductResponse.from(useCase.update(principal.toActor(), brandId, productId, request.toFields()));
    }

    @PostMapping("/{productId}/active")
    public OwnProductResponse setActive(@PathVariable Long brandId, @PathVariable Long productId,
                                        @Valid @RequestBody OwnProductActiveRequest request,
                                        @AuthenticationPrincipal ShopPrincipal principal) {
        return OwnProductResponse.from(useCase.setActive(principal.toActor(), brandId, productId, request.active()));
    }
}
