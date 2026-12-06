package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.PhoneVerificationConfirmRequest;
import com.greenlink.shop.adapter.in.web.dto.PhoneVerificationSendRequest;
import com.greenlink.shopcore.application.phoneverification.dto.PhoneVerificationConfirmed;
import com.greenlink.shopcore.application.phoneverification.usecase.PhoneVerificationUseCase;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** wreath 고객 휴대폰 인증(가입·비밀번호 찾기용). 로그인 전에 쓰므로 공개 API. */
@RestController
public class ShopCustomerPhoneVerificationController {

    private final PhoneVerificationUseCase useCase;
    private final ClientIpResolver clientIp;

    public ShopCustomerPhoneVerificationController(PhoneVerificationUseCase useCase, ClientIpResolver clientIp) {
        this.useCase = useCase;
        this.clientIp = clientIp;
    }

    @PostMapping("/api/shop/brands/{slug}/phone-verifications")
    public ResponseEntity<Void> send(@PathVariable String slug, @Valid @RequestBody PhoneVerificationSendRequest request,
                                     HttpServletRequest http) {
        useCase.send(slug, request.phone(), clientIp.resolve(http));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/shop/brands/{slug}/phone-verifications/confirm")
    public PhoneVerificationConfirmed confirm(@PathVariable String slug,
                                              @Valid @RequestBody PhoneVerificationConfirmRequest request,
                                              HttpServletRequest http) {
        return useCase.confirm(slug, request.phone(), request.code(), clientIp.resolve(http));
    }
}
