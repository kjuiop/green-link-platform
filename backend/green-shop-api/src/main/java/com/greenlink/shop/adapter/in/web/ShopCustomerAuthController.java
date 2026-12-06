package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.CustomerLoginRequest;
import com.greenlink.shop.adapter.in.web.dto.CustomerPasswordChangeRequest;
import com.greenlink.shop.adapter.in.web.dto.CustomerPasswordResetRequest;
import com.greenlink.shop.adapter.in.web.dto.CustomerPhoneChangeRequest;
import com.greenlink.shop.adapter.in.web.dto.CustomerProfileUpdateRequest;
import com.greenlink.shop.adapter.in.web.dto.CustomerWithdrawRequest;
import com.greenlink.shopcore.application.customerauth.usecase.CustomerAccountUseCase;
import org.springframework.web.bind.annotation.PatchMapping;
import com.greenlink.shop.adapter.in.web.dto.CustomerSignupRequest;
import com.greenlink.shop.adapter.in.web.dto.MemberOrderResponse;
import com.greenlink.shop.security.ShopCustomerPrincipal;
import com.greenlink.shopcore.application.customerauth.dto.CustomerMember;
import com.greenlink.shopcore.application.customerauth.dto.CustomerSession;
import com.greenlink.shopcore.application.customerauth.usecase.CustomerAuthUseCase;
import com.greenlink.shopcore.application.customerauth.usecase.CustomerKakaoAuthUseCase;
import com.greenlink.shop.adapter.in.web.dto.KakaoLoginRequest;
import com.greenlink.shop.adapter.in.web.dto.KakaoSignupCompleteRequest;
import com.greenlink.shopcore.application.customerauth.dto.KakaoLoginResult;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.Map;
import com.greenlink.shop.adapter.in.web.dto.PointSummaryResponse;
import com.greenlink.shopcore.application.point.usecase.CustomerPointUseCase;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * wreath 회원 가입·로그인·내 정보. 응답의 accessToken 은 wreath 프록시가 httpOnly 쿠키로 옮기고 본문에서 지운다.
 */
@RestController
public class ShopCustomerAuthController {

    private final CustomerAuthUseCase useCase;
    private final CustomerKakaoAuthUseCase kakaoUseCase;
    private final CustomerAccountUseCase accountUseCase;
    private final CustomerPointUseCase pointUseCase;
    private final ClientIpResolver clientIp;

    public ShopCustomerAuthController(CustomerAuthUseCase useCase, CustomerKakaoAuthUseCase kakaoUseCase,
                                      CustomerAccountUseCase accountUseCase, CustomerPointUseCase pointUseCase,
                                      ClientIpResolver clientIp) {
        this.useCase = useCase;
        this.kakaoUseCase = kakaoUseCase;
        this.accountUseCase = accountUseCase;
        this.pointUseCase = pointUseCase;
        this.clientIp = clientIp;
    }

    /** 카카오 로그인 화면 주소(wreath 서버가 state 를 만들어 요청하고 그 주소로 보낸다) */
    @GetMapping("/api/shop/brands/{slug}/customers/kakao/authorize-url")
    public Map<String, String> kakaoAuthorizeUrl(@PathVariable String slug, @RequestParam String redirectUri,
                                                 @RequestParam String state) {
        return Map.of("url", kakaoUseCase.authorizeUrl(slug, redirectUri, state));
    }

    /** 카카오 인가 코드로 로그인(처음이면 가입). 신규인데 카카오가 번호를 주지 않으면 phoneRequired + 가입 대기표 */
    @PostMapping("/api/shop/brands/{slug}/customers/kakao/login")
    public KakaoLoginResult kakaoLogin(@PathVariable String slug, @Valid @RequestBody KakaoLoginRequest request,
                                       HttpServletRequest http) {
        return kakaoUseCase.login(slug, request.code(), request.redirectUri(), clientIp.resolve(http));
    }

    /** 카카오 가입 마치기: 가입 대기표 + 문자 인증한 휴대폰 번호 */
    @PostMapping("/api/shop/brands/{slug}/customers/kakao/complete")
    public CustomerSession kakaoComplete(@PathVariable String slug,
                                         @Valid @RequestBody KakaoSignupCompleteRequest request,
                                         HttpServletRequest http) {
        return kakaoUseCase.completeSignup(slug, request.signupTicket(), request.name(), request.phone(), request.verificationToken(),
            clientIp.resolve(http));
    }

    @PostMapping("/api/shop/brands/{slug}/customers/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerSession signup(@PathVariable String slug, @Valid @RequestBody CustomerSignupRequest request,
                                  HttpServletRequest http) {
        return useCase.signup(slug, request.toCommand(), clientIp.resolve(http));
    }

    @PostMapping("/api/shop/brands/{slug}/customers/login")
    public CustomerSession login(@PathVariable String slug, @Valid @RequestBody CustomerLoginRequest request,
                                 HttpServletRequest http) {
        return useCase.login(slug, request.loginId(), request.password(), clientIp.resolve(http));
    }

    /** 휴대폰 인증으로 비밀번호 재설정. 응답은 아이디(로그인 토큰은 주지 않는다) */
    @PostMapping("/api/shop/brands/{slug}/customers/password-reset")
    public Map<String, String> resetPassword(@PathVariable String slug,
                                             @Valid @RequestBody CustomerPasswordResetRequest request,
                                             HttpServletRequest http) {
        return Map.of("loginId", useCase.resetPassword(slug, request.phone(), request.verificationToken(),
            request.newPassword(), clientIp.resolve(http)));
    }

    @GetMapping("/api/shop/brands/{slug}/customers/me")
    public CustomerMember me(@PathVariable String slug, @AuthenticationPrincipal ShopCustomerPrincipal principal) {
        return useCase.me(slug, require(principal).toToken());
    }

    @PatchMapping("/api/shop/brands/{slug}/customers/me")
    public CustomerMember updateMe(@PathVariable String slug, @Valid @RequestBody CustomerProfileUpdateRequest request,
                                   @AuthenticationPrincipal ShopCustomerPrincipal principal) {
        return accountUseCase.updateProfile(slug, require(principal).toToken(), request.toCommand());
    }

    /** 비밀번호 변경. 다른 기기 로그인은 끊기고, 지금 기기용 새 토큰은 wreath 프록시가 회원 쿠키로 옮긴다 */
    @PostMapping("/api/shop/brands/{slug}/customers/me/password")
    public Map<String, String> changePassword(@PathVariable String slug,
                                              @Valid @RequestBody CustomerPasswordChangeRequest request,
                                              @AuthenticationPrincipal ShopCustomerPrincipal principal,
                                              HttpServletRequest http) {
        return Map.of("accessToken", accountUseCase.changePassword(slug, require(principal).toToken(),
            request.currentPassword(), request.newPassword(), clientIp.resolve(http)));
    }

    /** 휴대폰 번호 변경. 비밀번호 변경과 같이 다른 기기는 끊기고, 새 토큰은 wreath 프록시가 회원 쿠키로 옮긴다 */
    @PostMapping("/api/shop/brands/{slug}/customers/me/phone")
    public CustomerSession changePhone(@PathVariable String slug, @Valid @RequestBody CustomerPhoneChangeRequest request,
                                       @AuthenticationPrincipal ShopCustomerPrincipal principal, HttpServletRequest http) {
        return accountUseCase.changePhone(slug, require(principal).toToken(), request.phone(),
            request.verificationToken(), request.password(), clientIp.resolve(http));
    }

    /** 탈퇴. wreath 프록시가 성공(204) 응답이면 회원 쿠키를 지운다 */
    @PostMapping("/api/shop/brands/{slug}/customers/me/withdraw")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@PathVariable String slug, @Valid @RequestBody CustomerWithdrawRequest request,
                         @AuthenticationPrincipal ShopCustomerPrincipal principal, HttpServletRequest http) {
        accountUseCase.withdraw(slug, require(principal).toToken(), request.password(), clientIp.resolve(http));
    }

    @GetMapping("/api/shop/brands/{slug}/customers/me/orders")
    public List<MemberOrderResponse> myOrders(@PathVariable String slug,
                                        @AuthenticationPrincipal ShopCustomerPrincipal principal) {
        return useCase.myOrders(slug, require(principal).toToken()).stream().map(MemberOrderResponse::from).toList();
    }

    /** 내 포인트: 잔액·적립 예정(배송 전 회원 주문)·지금 계정 가입 이후 내역 */
    @GetMapping("/api/shop/brands/{slug}/customers/me/points")
    public PointSummaryResponse myPoints(@PathVariable String slug,
                                         @AuthenticationPrincipal ShopCustomerPrincipal principal) {
        return PointSummaryResponse.forMember(pointUseCase.myPoints(slug, require(principal).toToken()));
    }

    private static ShopCustomerPrincipal require(ShopCustomerPrincipal principal) {
        if (principal == null) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_UNAUTHORIZED);
        }
        return principal;
    }
}
