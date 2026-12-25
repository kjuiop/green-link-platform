package com.greenlink.shopcore.application.customerauth.service;

import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import com.greenlink.shopcore.application.point.service.ShopPointLedger;
import com.greenlink.shopcore.application.customerauth.dto.CustomerMember;
import com.greenlink.shopcore.application.customerauth.dto.CustomerProfileUpdate;
import com.greenlink.shopcore.application.customerauth.dto.CustomerSession;
import com.greenlink.shopcore.application.customerauth.dto.CustomerToken;
import com.greenlink.shopcore.application.customerauth.port.CustomerPasswordHasher;
import com.greenlink.shopcore.application.customerauth.port.CustomerTokenIssuer;
import com.greenlink.shopcore.application.customerauth.usecase.CustomerAccountUseCase;
import com.greenlink.shopcore.application.phoneverification.usecase.PhoneVerificationUseCase;
import com.greenlink.shopcore.domain.customer.model.MemberAccount;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerContactRepository;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

/** wreath 내 정보: 이름·선택 정보·광고 수신 수정, 비밀번호·휴대폰 번호 변경, 탈퇴 */
@Service
public class CustomerAccountService implements CustomerAccountUseCase {

    static final String WITHDRAW_REASON = "회원 탈퇴";

    private final CustomerTokenResolver tokenResolver;
    private final ShopCustomerRepository customerRepository;
    private final CustomerPasswordHasher passwordHasher;
    private final CustomerTokenIssuer tokenIssuer;
    private final SignupRateLimiter rateLimiter;
    private final PhoneVerificationUseCase phoneVerification;
    private final ShopOrderRepository orderRepository;
    private final ShopPointLedger pointLedger;
    private final ShopCustomerContactRepository contactRepository;
    private final Clock clock;

    @SuppressWarnings("java:S107")
    public CustomerAccountService(CustomerTokenResolver tokenResolver, ShopCustomerRepository customerRepository,
                                  CustomerPasswordHasher passwordHasher, CustomerTokenIssuer tokenIssuer,
                                  SignupRateLimiter rateLimiter, PhoneVerificationUseCase phoneVerification,
                                  ShopOrderRepository orderRepository, ShopPointLedger pointLedger, Clock clock,
                                  ShopCustomerContactRepository contactRepository) {
        this.contactRepository = contactRepository;
        this.tokenResolver = tokenResolver;
        this.customerRepository = customerRepository;
        this.phoneVerification = phoneVerification;
        this.orderRepository = orderRepository;
        this.pointLedger = pointLedger;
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

    /**
     * 새 번호 인증을 통과한 뒤에만 그 번호의 가입 여부를 알린다(번호 떠보기 방지).
     * 현재 비밀번호가 틀리면 실패 횟수를 남기므로 업무 예외로는 되돌리지 않는다(그 전에는 저장한 것이 없다).
     * 한 트랜잭션: 저장이 실패하면 주문 이동·비회원 삭제·인증 토큰 소진이 모두 되돌아간다.
     */
    @Override
    @Transactional(noRollbackFor = ShopBusinessException.class)
    public CustomerSession changePhone(String slug, CustomerToken token, String phone, String verificationToken,
                                       String password, String clientKey) {
        acquire(clientKey);
        ShopCustomer member = tokenResolver.resolve(slug, token);
        String digits = phone == null ? "" : phone.replaceAll("\\D", "");
        if (!CustomerAuthService.PHONE.matcher(digits).matches()) {
            throw new ShopBusinessException(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        }
        if (digits.equals(member.getPhone())) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_PHONE_SAME);
        }
        Long brandId = member.getBrandId();
        phoneVerification.requireValid(brandId, digits, verificationToken);
        if (member.getAccount().hasPassword()) {
            verifyCurrent(member, password);
        }
        Optional<ShopCustomer> existing = customerRepository.findByBrandIdAndPhone(brandId, digits);
        if (existing.isPresent() && existing.get().isMember()) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_PHONE_IN_USE);
        }
        phoneVerification.consume(brandId, digits, verificationToken);
        existing.ifPresent(guest -> {
            orderRepository.moveToCustomer(brandId, guest.getId(), member.getId());
            pointLedger.mergeGuest(brandId, guest.getId(), member.getId());
            // 비회원 고객에 등록해 둔 연락처도 회원 고객으로(#1142). 병합이라 50개 한도는 보지 않는다
            contactRepository.moveToCustomer(brandId, guest.getId(), member.getId());
            member.absorbGuest(guest);
            customerRepository.deleteGuest(guest);
        });
        member.changePhone(digits);
        member.getAccount().revokeTokens(LocalDateTime.now(clock));
        customerRepository.savePhone(member);
        return new CustomerSession(tokenIssuer.issueCustomer(member.getId(), brandId), CustomerMember.from(member));
    }

    @Override
    @Transactional(noRollbackFor = ShopBusinessException.class)
    public void withdraw(String slug, CustomerToken token, String password, String clientKey) {
        acquire(clientKey);
        ShopCustomer member = tokenResolver.resolve(slug, token);
        if (member.getAccount().hasPassword()) {
            verifyCurrent(member, password);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        pointLedger.expireAll(member, WITHDRAW_REASON, now);
        member.withdraw(now);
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
