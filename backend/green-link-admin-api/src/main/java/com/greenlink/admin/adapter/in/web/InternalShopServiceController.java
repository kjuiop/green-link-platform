package com.greenlink.admin.adapter.in.web;

import com.greenlink.admin.adapter.in.web.dto.ShopReassignOrderRequest;
import com.greenlink.admin.adapter.in.web.dto.ShopUpdateDeliveryRequest;
import com.greenlink.core.application.shopservice.usecase.UpdateShopOrderDeliveryUseCase;
import com.greenlink.core.application.shopservice.dto.ShopVendorCandidate;
import com.greenlink.core.application.shopservice.usecase.ReassignShopOrderUseCase;
import com.greenlink.admin.adapter.in.web.dto.ShopServiceOrderRequest;
import com.greenlink.admin.security.InternalSecretVerifier;
import com.greenlink.core.application.shopservice.dto.ShopCatalogProductPage;
import com.greenlink.core.application.shopservice.dto.ShopCatalogVendorResult;
import com.greenlink.core.application.shopservice.dto.ShopOrderResult;
import com.greenlink.core.application.shopservice.dto.ShopOrderStatusResult;
import com.greenlink.core.application.shopservice.dto.ShopProductResult;
import com.greenlink.core.application.shopservice.dto.ShopVendorResult;
import com.greenlink.core.application.shopservice.usecase.GetShopCatalogSnapshotUseCase;
import com.greenlink.core.application.shopservice.usecase.GetShopCatalogUseCase;
import com.greenlink.core.application.shopservice.usecase.GetShopOrderStatusUseCase;
import com.greenlink.core.application.shopservice.usecase.GetShopOrderPhotosUseCase;
import com.greenlink.core.application.shopservice.dto.ShopOrderPhotoResult;
import com.greenlink.core.application.shopservice.usecase.PlaceShopOrderUseCase;
import com.greenlink.core.application.shopservice.usecase.SendShopVerificationSmsUseCase;
import com.greenlink.admin.adapter.in.web.dto.ShopVerificationSmsRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** shop(green-shop-api)이 서버 간 호출로 쓰는 카탈로그·발주·상태 조회 API. */
@RestController
@RequestMapping("/internal/shop")
public class InternalShopServiceController {

    private static final String SECRET_HEADER = "X-Internal-Secret";

    private final InternalSecretVerifier secretVerifier;
    private final GetShopCatalogUseCase catalogUseCase;
    private final GetShopCatalogSnapshotUseCase snapshotUseCase;
    private final PlaceShopOrderUseCase placeOrderUseCase;
    private final GetShopOrderStatusUseCase statusUseCase;
    private final SendShopVerificationSmsUseCase verificationSmsUseCase;
    private final ReassignShopOrderUseCase reassignUseCase;
    private final GetShopOrderPhotosUseCase photosUseCase;
    private final UpdateShopOrderDeliveryUseCase deliveryUseCase;

    public InternalShopServiceController(InternalSecretVerifier secretVerifier,
                                         GetShopCatalogUseCase catalogUseCase,
                                         GetShopCatalogSnapshotUseCase snapshotUseCase,
                                         PlaceShopOrderUseCase placeOrderUseCase,
                                         GetShopOrderStatusUseCase statusUseCase,
                                         SendShopVerificationSmsUseCase verificationSmsUseCase,
                                         ReassignShopOrderUseCase reassignUseCase,
                                         GetShopOrderPhotosUseCase photosUseCase,
                                         UpdateShopOrderDeliveryUseCase deliveryUseCase) {
        this.reassignUseCase = reassignUseCase;
        this.deliveryUseCase = deliveryUseCase;
        this.photosUseCase = photosUseCase;
        this.secretVerifier = secretVerifier;
        this.catalogUseCase = catalogUseCase;
        this.snapshotUseCase = snapshotUseCase;
        this.placeOrderUseCase = placeOrderUseCase;
        this.statusUseCase = statusUseCase;
        this.verificationSmsUseCase = verificationSmsUseCase;
    }

    @GetMapping("/vendors")
    public List<ShopVendorResult> vendors(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                          @RequestParam(required = false) String sido,
                                          @RequestParam(required = false) String sigungu) {
        secretVerifier.require(secret);
        return catalogUseCase.getVendors(sido, sigungu);
    }

    @GetMapping("/vendors/{companyId}/products")
    public List<ShopProductResult> products(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                            @PathVariable Long companyId) {
        secretVerifier.require(secret);
        return catalogUseCase.getProducts(companyId);
    }

    @GetMapping("/catalog/vendors")
    public List<ShopCatalogVendorResult> catalogVendors(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret) {
        secretVerifier.require(secret);
        return snapshotUseCase.getVendors();
    }

    @GetMapping("/catalog/products")
    public ShopCatalogProductPage catalogProducts(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestParam(defaultValue = "0") long afterId,
            @RequestParam(defaultValue = "200") int size) {
        secretVerifier.require(secret);
        return snapshotUseCase.getProducts(afterId, size);
    }

    @PostMapping("/orders")
    public ShopOrderResult placeOrder(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                      @RequestBody @Valid ShopServiceOrderRequest req) {
        secretVerifier.require(secret);
        return placeOrderUseCase.place(req.toCommand());
    }

    @GetMapping("/orders/{externalRef}")
    public ShopOrderStatusResult orderStatus(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                             @PathVariable String externalRef) {
        secretVerifier.require(secret);
        return statusUseCase.getStatus(externalRef);
    }

    /** shop 주문 상세의 배송완료 사진(#1123). */
    @GetMapping("/orders/{externalRef}/photos")
    public List<ShopOrderPhotoResult> orderPhotos(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                                  @PathVariable String externalRef) {
        secretVerifier.require(secret);
        return photosUseCase.getPhotos(externalRef);
    }

    /** 거절된 주문을 다시 발주할 수 있는 수주업체(#1072). sido·sigungu 는 shop 주문의 배송 지역. */
    @GetMapping("/orders/{externalRef}/vendor-candidates")
    public List<ShopVendorCandidate> vendorCandidates(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                                      @PathVariable String externalRef,
                                                      @RequestParam(required = false) String sido,
                                                      @RequestParam(required = false) String sigungu) {
        secretVerifier.require(secret);
        return reassignUseCase.candidates(externalRef, sido, sigungu);
    }

    /** 거절된 주문의 수주업체를 바꿔 발주대기로(#1072). */
    @PostMapping("/orders/{externalRef}/reassign")
    public ShopOrderResult reassign(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                    @PathVariable String externalRef,
                                    @RequestBody @Valid ShopReassignOrderRequest req) {
        secretVerifier.require(secret);
        return reassignUseCase.reassign(externalRef, req.vendorCompanyId(), req.expectedTotalAmount(), req.sido(),
            req.sigungu());
    }

    /** shop 에서 고친 배송지·빈소를 온우림 주문에 반영(#1196). 배송완료·취소 주문은 SHOPSVC_009. */
    @PutMapping("/orders/{externalRef}/delivery")
    public ShopOrderResult updateDelivery(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                          @PathVariable String externalRef,
                                          @RequestBody @Valid ShopUpdateDeliveryRequest req) {
        secretVerifier.require(secret);
        return deliveryUseCase.updateDelivery(externalRef, req.address(), req.addressDetail(), req.placeName(),
            req.actorAdminId());
    }

    /** shop 고객 휴대폰 인증 문자 발송(정해진 문구만). */
    @PostMapping("/verification-sms")
    public void sendVerificationSms(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                    @RequestBody ShopVerificationSmsRequest req) {
        secretVerifier.require(secret);
        verificationSmsUseCase.sendShopVerification(req.brandName(), req.phone(), req.code());
    }
}
