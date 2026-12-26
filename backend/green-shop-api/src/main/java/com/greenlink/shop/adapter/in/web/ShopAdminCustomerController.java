package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.AdjustPointRequest;
import com.greenlink.shop.adapter.in.web.dto.PointSummaryResponse;
import com.greenlink.shopcore.application.point.usecase.ShopPointManagementUseCase;
import com.greenlink.shop.adapter.in.web.dto.AdminCustomerDetailResponse;
import com.greenlink.shop.adapter.in.web.dto.AdminCustomerListResponse;
import com.greenlink.shop.adapter.in.web.dto.CustomerDuplicatesResponse;
import com.greenlink.shop.adapter.in.web.dto.CustomerProfileRequest;
import com.greenlink.shop.adapter.in.web.dto.UpdateCustomerMemoRequest;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.customer.usecase.ShopCustomerManagementUseCase;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDateTime;

/** 고객 관리 — 슈퍼·파트너·브랜드 관리자 공용(브랜드 접근 규칙은 주문 관리와 같다). */
@RestController
@RequestMapping("/api/brands/{brandId}/customers")
public class ShopAdminCustomerController {

    private final ShopCustomerManagementUseCase customerUseCase;
    private final ShopPointManagementUseCase pointUseCase;
    private final Clock clock;

    private final com.greenlink.shopcore.application.point.usecase.ShopPointRateUseCase pointRates;

    public ShopAdminCustomerController(ShopCustomerManagementUseCase customerUseCase,
                                       ShopPointManagementUseCase pointUseCase, Clock clock,
                                       com.greenlink.shopcore.application.point.usecase.ShopPointRateUseCase pointRates) {
        this.pointRates = pointRates;
        this.customerUseCase = customerUseCase;
        this.pointUseCase = pointUseCase;
        this.clock = clock;
    }

    @GetMapping
    public AdminCustomerListResponse list(@PathVariable Long brandId,
                                          @RequestParam(required = false) String keyword,
                                          @RequestParam(required = false) ShopCustomerSegment segment,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "20") int size,
                                          @AuthenticationPrincipal ShopPrincipal principal) {
        var view = customerUseCase.list(principal.toActor(), brandId, keyword, segment, page, size);
        var ids = view.items().stream().map(s -> s.customer().getId()).toList();
        return AdminCustomerListResponse.from(view, pointRates.customerRates(brandId, ids), pointRates.balances(ids));
    }

    /** 고객 기본 적립률(#1207). rate null = 미설정 */
    public record PointRateRequest(java.math.BigDecimal rate) {}

    public record PointRateResponse(java.math.BigDecimal rate) {}

    /** 브랜드 기본 적립률(#1213) — 고객률 미설정 고객에 쓴다. rate null = 미설정(0%) */
    @GetMapping("/point-default-rate")
    public PointRateResponse brandPointRate(@PathVariable Long brandId, @AuthenticationPrincipal ShopPrincipal principal) {
        return new PointRateResponse(com.greenlink.shopcore.domain.point.model.PointRate.toPercent(
            pointRates.brandRate(principal.toActor(), brandId)));
    }

    @PutMapping("/point-default-rate")
    public PointRateResponse updateBrandPointRate(@PathVariable Long brandId, @RequestBody PointRateRequest request,
                                                  @AuthenticationPrincipal ShopPrincipal principal) {
        pointRates.setBrandRate(principal.toActor(), brandId, request.rate());
        return new PointRateResponse(com.greenlink.shopcore.domain.point.model.PointRate.toPercent(
            pointRates.brandRate(principal.toActor(), brandId)));
    }

    @GetMapping("/{customerId}/point-rate")
    public PointRateResponse pointRate(@PathVariable Long brandId, @PathVariable Long customerId,
                                       @AuthenticationPrincipal ShopPrincipal principal) {
        customerUseCase.get(principal.toActor(), brandId, customerId);
        return new PointRateResponse(com.greenlink.shopcore.domain.point.model.PointRate.toPercent(
            pointRates.customerRates(brandId, java.util.List.of(customerId)).get(customerId)));
    }

    @PutMapping("/{customerId}/point-rate")
    public PointRateResponse updatePointRate(@PathVariable Long brandId, @PathVariable Long customerId,
                                             @RequestBody PointRateRequest request,
                                             @AuthenticationPrincipal ShopPrincipal principal) {
        pointRates.setCustomerRate(principal.toActor(), brandId, customerId, request.rate());
        return new PointRateResponse(com.greenlink.shopcore.domain.point.model.PointRate.toPercent(
            pointRates.customerRates(brandId, java.util.List.of(customerId)).get(customerId)));
    }

    /** 직원 고객 등록(#1095). 유선 번호 가능, 같은 번호가 있으면 409 SHOP_CUSTOMER_004 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminCustomerDetailResponse register(@PathVariable Long brandId, @RequestBody CustomerProfileRequest request,
                                                @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminCustomerDetailResponse.from(
            customerUseCase.register(principal.toActor(), brandId, request.toCommand()), LocalDateTime.now(clock));
    }

    /** 등록 전 중복 찾기(#1095): 같은 전화번호(등록 불가)·같은 사업자번호(경고) */
    @GetMapping("/duplicates")
    public CustomerDuplicatesResponse duplicates(@PathVariable Long brandId,
                                                 @RequestParam(required = false) String phone,
                                                 @RequestParam(required = false) String bizNo,
                                                 @AuthenticationPrincipal ShopPrincipal principal) {
        return CustomerDuplicatesResponse.from(customerUseCase.duplicates(principal.toActor(), brandId, phone, bizNo));
    }

    /** 이름(비회원만)·거래처 정보 수정(#1095). 전화번호는 바꾸지 않는다 */
    @PutMapping("/{customerId}/profile")
    public AdminCustomerDetailResponse updateProfile(@PathVariable Long brandId, @PathVariable Long customerId,
                                                     @RequestBody CustomerProfileRequest request,
                                                     @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminCustomerDetailResponse.from(
            customerUseCase.updateProfile(principal.toActor(), brandId, customerId, request.toCommand()),
            LocalDateTime.now(clock));
    }

    @GetMapping("/{customerId}")
    public AdminCustomerDetailResponse get(@PathVariable Long brandId, @PathVariable Long customerId,
                                           @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminCustomerDetailResponse.from(customerUseCase.get(principal.toActor(), brandId, customerId),
            LocalDateTime.now(clock));
    }

    @PutMapping("/{customerId}/memo")
    public AdminCustomerDetailResponse updateMemo(@PathVariable Long brandId, @PathVariable Long customerId,
                                                  @Valid @RequestBody UpdateCustomerMemoRequest request,
                                                  @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminCustomerDetailResponse.from(
            customerUseCase.updateMemo(principal.toActor(), brandId, customerId, request.memo()),
            LocalDateTime.now(clock));
    }

    @GetMapping("/{customerId}/points")
    public PointSummaryResponse points(@PathVariable Long brandId, @PathVariable Long customerId,
                                       @AuthenticationPrincipal ShopPrincipal principal) {
        return PointSummaryResponse.forAdmin(pointUseCase.history(principal.toActor(), brandId, customerId));
    }

    /** 지급(+)·차감(−), 사유 필수, 회원만 */
    @PostMapping("/{customerId}/points/adjust")
    public PointSummaryResponse adjustPoints(@PathVariable Long brandId, @PathVariable Long customerId,
                                             @Valid @RequestBody AdjustPointRequest request,
                                             @AuthenticationPrincipal ShopPrincipal principal) {
        return PointSummaryResponse.forAdmin(
            pointUseCase.adjust(principal.toActor(), brandId, customerId, request.amount(), request.reason()));
    }
}
