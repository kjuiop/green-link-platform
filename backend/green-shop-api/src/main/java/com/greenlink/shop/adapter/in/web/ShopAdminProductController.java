package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.OwnProductActiveRequest;
import com.greenlink.shop.adapter.in.web.dto.OwnProductRequest;
import com.greenlink.shop.adapter.in.web.dto.OwnProductResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.ownproduct.port.ProductPhotoStorage;
import com.greenlink.shopcore.application.ownproduct.usecase.OwnProductManagementUseCase;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductCategory;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductFilter;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * 자체 상품 관리(#1099) — 메뉴 "상품 관리"(/products). 운영에서 메뉴별 API 권한을 켤 때
 * /api/brands/{@literal *}/products/** 를 그 메뉴에 등록해야 한다. 주문 팝업 조회는 주문 관리 아래(/orders/intake/own-products).
 */
@RestController
@RequestMapping("/api/brands/{brandId}/products")
public class ShopAdminProductController {

    private final OwnProductManagementUseCase useCase;
    private final ProductPhotoStorage photoStorage;

    /** 적립정책 변경(#1207). percent 는 PRODUCT_RATE 일 때만 */
    public record PointPolicyRequest(com.greenlink.shopcore.domain.point.model.ProductPointPolicy policy,
                                     java.math.BigDecimal rate) {}

    private final com.greenlink.shopcore.application.point.usecase.ShopPointRateUseCase pointRates;

    public ShopAdminProductController(OwnProductManagementUseCase useCase, ProductPhotoStorage photoStorage,
                                      com.greenlink.shopcore.application.point.usecase.ShopPointRateUseCase pointRates) {
        this.pointRates = pointRates;
        this.useCase = useCase;
        this.photoStorage = photoStorage;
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
        var result = useCase.list(principal.toActor(), brandId,
            new OwnProductFilter(category, priceBand, active, keyword), page, size);
        var points = pointRates.productSettings(brandId,
            result.items().stream().map(com.greenlink.shopcore.domain.ownproduct.model.OwnProduct::getId).toList());
        return OwnProductResponse.ListResponse.from(result, photoStorage::urlOf, points);
    }

    @PutMapping("/{productId}/point-policy")
    public OwnProductResponse.PointPolicy pointPolicy(@PathVariable Long brandId, @PathVariable Long productId,
                                                     @RequestBody PointPolicyRequest request,
                                                     @AuthenticationPrincipal ShopPrincipal principal) {
        var s = pointRates.setProductPolicy(principal.toActor(), brandId, productId, request.policy(), request.rate());
        return OwnProductResponse.PointPolicy.from(s);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OwnProductResponse create(@PathVariable Long brandId, @RequestBody OwnProductRequest request,
                                     @AuthenticationPrincipal ShopPrincipal principal) {
        return OwnProductResponse.from(useCase.create(principal.toActor(), brandId, request.toFields()),
            photoStorage::urlOf);
    }

    @PutMapping("/{productId}")
    public OwnProductResponse update(@PathVariable Long brandId, @PathVariable Long productId,
                                     @RequestBody OwnProductRequest request,
                                     @AuthenticationPrincipal ShopPrincipal principal) {
        return OwnProductResponse.from(useCase.update(principal.toActor(), brandId, productId, request.toFields()),
            photoStorage::urlOf);
    }

    @PostMapping("/{productId}/active")
    public OwnProductResponse setActive(@PathVariable Long brandId, @PathVariable Long productId,
                                        @Valid @RequestBody OwnProductActiveRequest request,
                                        @AuthenticationPrincipal ShopPrincipal principal) {
        return OwnProductResponse.from(useCase.setActive(principal.toActor(), brandId, productId, request.active()),
            photoStorage::urlOf);
    }

    /** 대표 사진 올리기·바꾸기(#1103). multipart "file", 10MB 이하 jpg·png */
    @PostMapping("/{productId}/photo")
    public OwnProductResponse uploadPhoto(@PathVariable Long brandId, @PathVariable Long productId,
                                          @RequestPart("file") MultipartFile file,
                                          @AuthenticationPrincipal ShopPrincipal principal) {
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException e) {
            throw new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_PHOTO_INVALID);
        }
        return OwnProductResponse.from(useCase.uploadPhoto(principal.toActor(), brandId, productId, content),
            photoStorage::urlOf);
    }

    @DeleteMapping("/{productId}/photo")
    public OwnProductResponse deletePhoto(@PathVariable Long brandId, @PathVariable Long productId,
                                          @AuthenticationPrincipal ShopPrincipal principal) {
        return OwnProductResponse.from(useCase.deletePhoto(principal.toActor(), brandId, productId),
            photoStorage::urlOf);
    }
}
