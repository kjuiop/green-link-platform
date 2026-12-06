package com.greenlink.shopcore.application.customerauth.service;

import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import com.greenlink.shopcore.application.customerauth.dto.CustomerMember;
import com.greenlink.shopcore.application.customerauth.dto.CustomerProfileUpdate;
import com.greenlink.shopcore.application.customerauth.dto.CustomerToken;
import com.greenlink.shopcore.application.customerauth.port.CustomerPasswordHasher;
import com.greenlink.shopcore.application.customerauth.port.CustomerTokenIssuer;
import com.greenlink.shopcore.application.customerauth.usecase.CustomerAccountUseCase;
import com.greenlink.shopcore.domain.customer.model.MemberAccount;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/** wreath 내 정보: 이름·선택 정보·광고 수신 수정, 비밀번호 변경, 탈퇴 */
@Service
public class CustomerAccountService implements CustomerAccountUseCase {

    private final CustomerTokenResolver tokenResolver;
    private final ShopCustomerRepository customerRepository;
    private final CustomerPasswordHasher passwordHasher;
    private final CustomerTokenIssuer tokenIssuer;
    private final SignupRateLimiter rateLimiter;
    private final Clock clock;

    public CustomerAccountService(CustomerTokenResolver tokenResolver, ShopCustomerRepository customerRepository,
                                  CustomerPasswordHasher passwordHasher, CustomerTokenIssuer tokenIssuer,
                                  SignupRateLimiter rateLimiter, Clock clock) {
        this.tokenResolver = tokenResolver;
        this.customerRepository = customerRepository;
        this.passwordHasher = passwordHasher;
        this.tokenIssuer = tokenIssuer;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
    }

    @Override
    @Transactional
    public CustomerMember updateProfile(String slug, CustomerToken token, CustomerProfileUpdate update) {
        ShopCustomer member = tokenResolver.resolve(slug, token);
        LocalDateTime now = LocalDateTime.now(clock);
        member.rename(update.name());
        MemberAccount account = member.getAccount();
        account.updateOptional(update.optionalAgreed()
            ? CustomerAuthService.profileOf(update.gender(), update.ageRange(), update.birthday(), update.birthyear(),
                now.toLocalDate(), ShopErrorCode.CUSTOMER_PROFILE_INVALID)
            : null, now);
        account.updateMarketing(update.marketingAgreed(), now);
        return CustomerMember.from(customerRepository.saveMember(member));
    }

    /**
     * 현재 비밀번호가 틀리면 로그인 실패와 같이 횟수를 남기므로 업무 예외로는 되돌리지 않는다.
     * 바꾸면 이전 토큰을 모두 끊고(다른 기기 로그아웃) 지금 기기에는 새 토큰을 준다.
     */
    @Override
    @Transactional(noRollbackFor = ShopBusinessException.class)
    public String changePassword(String slug, CustomerToken token, String currentPassword, String newPassword,
                               String clientKey) {
        acquire(clientKey);
        ShopCustomer member = tokenResolver.resolve(slug, token);
        MemberAccount account = member.getAccount();
        if (!account.hasPassword()) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_KAKAO_ONLY);
        }
        if (!CustomerAuthService.validPassword(newPassword)) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_PASSWORD_INVALID);
        }
        verifyCurrent(member, currentPassword);
        account.resetPassword(passwordHasher.hash(newPassword));
        account.revokeTokens(LocalDateTime.now(clock));
        customerRepository.savePassword(member);
        return tokenIssuer.issueCustomer(member.getId(), member.getBrandId());
    }

    @Override
    @Transactional(noRollbackFor = ShopBusinessException.class)
    public void withdraw(String slug, CustomerToken token, String password, String clientKey) {
        acquire(clientKey);
        ShopCustomer member = tokenResolver.resolve(slug, token);
        if (member.getAccount().hasPassword()) {
            verifyCurrent(member, password);
        }
        member.withdraw(LocalDateTime.now(clock));
        customerRepository.saveWithdrawal(member);
    }

    /** 잠겨 있으면 거부, 틀리면 실패 횟수를 남긴다(쿠키를 훔친 사람이 비밀번호를 대입하지 못하게) */
    private void verifyCurrent(ShopCustomer member, String password) {
        LocalDateTime now = LocalDateTime.now(clock);
        MemberAccount account = member.getAccount();
        if (account.isLocked(now)) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_LOCKED);
        }
        if (!passwordHasher.matches(password == null ? "" : password, account.getPasswordHash())) {
            account.recordLoginFailure(now);
            customerRepository.saveLoginState(member);
            throw new ShopBusinessException(account.isLocked(now)
                ? ShopErrorCode.CUSTOMER_LOCKED : ShopErrorCode.CUSTOMER_PASSWORD_MISMATCH);
        }
        if (account.recordLoginSuccess()) {
            customerRepository.saveLoginState(member);
        }
    }

    private void acquire(String clientKey) {
        if (!rateLimiter.tryAcquire(Bucket.CUSTOMER_LOGIN, clientKey)) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_RATE_LIMITED);
        }
    }
}
