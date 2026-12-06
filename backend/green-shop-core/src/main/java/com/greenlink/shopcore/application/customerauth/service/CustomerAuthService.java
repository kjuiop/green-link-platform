package com.greenlink.shopcore.application.customerauth.service;

import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import com.greenlink.shopcore.application.customerauth.dto.CustomerMember;
import com.greenlink.shopcore.application.customerauth.dto.CustomerSession;
import com.greenlink.shopcore.application.customerauth.dto.CustomerSignupCommand;
import com.greenlink.shopcore.application.customerauth.dto.CustomerToken;
import com.greenlink.shopcore.application.customerauth.port.CustomerPasswordHasher;
import com.greenlink.shopcore.application.customerauth.port.CustomerTokenIssuer;
import com.greenlink.shopcore.application.customerauth.usecase.CustomerAuthUseCase;
import com.greenlink.shopcore.application.phoneverification.usecase.PhoneVerificationUseCase;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.customer.model.MemberAccount;
import com.greenlink.shopcore.domain.customer.model.MemberConsent;
import com.greenlink.shopcore.domain.customer.model.MemberProfile;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.MonthDay;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** wreath 일반 회원가입·로그인. 회원 = 같은 브랜드·같은 휴대폰 shop 고객에 계정을 붙인 것. */
@Service
public class CustomerAuthService implements CustomerAuthUseCase {

    static final int MY_ORDERS_LIMIT = 50;
    static final int MIN_AGE = 14;
    private static final Pattern LOGIN_ID = Pattern.compile("^[a-z0-9]{4,20}$");
    private static final Pattern LETTER = Pattern.compile("[A-Za-z]");
    private static final Pattern DIGIT = Pattern.compile("\\d");
    private static final Pattern PHONE = Pattern.compile("^01\\d{8,9}$");
    private static final Pattern VERSION = Pattern.compile("^[A-Za-z0-9.\\-]{1,20}$");
    private static final Pattern MMDD = Pattern.compile("^\\d{4}$");
    private static final Pattern YEAR = Pattern.compile("^\\d{4}$");
    private static final Set<String> GENDERS = Set.of("FEMALE", "MALE");
    private static final Set<String> AGE_RANGES = Set.of("10대", "20대", "30대", "40대", "50대", "60대", "70대 이상");
    private static final int NAME_MAX = 50;
    private static final int PASSWORD_MIN = 8;
    private static final int PASSWORD_MAX = 64;

    private final ShopBrandRepository brandRepository;
    private final ShopCustomerRepository customerRepository;
    private final ShopOrderRepository orderRepository;
    private final PhoneVerificationUseCase phoneVerification;
    private final CustomerPasswordHasher passwordHasher;
    private final CustomerTokenIssuer tokenIssuer;
    private final SignupRateLimiter rateLimiter;
    private final CustomerTokenResolver tokenResolver;
    private final Clock clock;

    @SuppressWarnings("java:S107")
    public CustomerAuthService(ShopBrandRepository brandRepository, ShopCustomerRepository customerRepository,
                               ShopOrderRepository orderRepository, PhoneVerificationUseCase phoneVerification,
                               CustomerPasswordHasher passwordHasher, CustomerTokenIssuer tokenIssuer,
                               SignupRateLimiter rateLimiter, CustomerTokenResolver tokenResolver, Clock clock) {
        this.brandRepository = brandRepository;
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
        this.phoneVerification = phoneVerification;
        this.passwordHasher = passwordHasher;
        this.tokenIssuer = tokenIssuer;
        this.rateLimiter = rateLimiter;
        this.tokenResolver = tokenResolver;
        this.clock = clock;
    }

    /**
     * 같은 번호 고객이 없으면 새 회원, 비회원이면 회원으로 전환, 이미 회원이면 거부.
     * 아이디 중복·이미 회원은 휴대폰 인증 토큰을 쓰기 전에 거부한다(인증을 다시 받지 않게).
     * 한 트랜잭션: 저장이 실패하면 인증 토큰 소진도 되돌아간다.
     */
    @Override
    @Transactional
    public CustomerSession signup(String slug, CustomerSignupCommand cmd, String clientKey) {
        if (!rateLimiter.tryAcquire(Bucket.CUSTOMER_SIGNUP, clientKey)) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_RATE_LIMITED);
        }
        ShopBrand brand = findBrand(slug);
        LocalDateTime now = LocalDateTime.now(clock);
        String loginId = normalizeLoginId(cmd.loginId());
        String phone = cmd.phone() == null ? "" : cmd.phone().replaceAll("\\D", "");
        String name = cmd.name() == null ? "" : cmd.name().strip();
        validate(cmd, loginId, phone, name);
        MemberProfile profile = cmd.optionalAgreed() ? profileOf(cmd, now.toLocalDate()) : MemberProfile.EMPTY;

        if (customerRepository.existsByBrandIdAndLoginId(brand.getId(), loginId)) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_LOGIN_ID_TAKEN);
        }
        // 같은 번호가 이미 회원인지는 그 번호를 인증한 사람에게만 알린다
        phoneVerification.requireValid(brand.getId(), phone, cmd.verificationToken());
        Optional<ShopCustomer> existing = customerRepository.findByBrandIdAndPhone(brand.getId(), phone);
        if (existing.filter(ShopCustomer::isMember).isPresent()) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_ALREADY_MEMBER);
        }
        phoneVerification.consume(brand.getId(), phone, cmd.verificationToken());

        MemberConsent consent = new MemberConsent(cmd.termsVersion().strip(), cmd.privacyVersion().strip(), now,
            cmd.optionalAgreed() ? now : null, cmd.marketingAgreed(), cmd.marketingAgreed() ? now : null);
        MemberAccount account = MemberAccount.join(loginId, passwordHasher.hash(cmd.password()), profile, consent, now);
        ShopCustomer member = existing
            .map(guest -> {
                guest.joinAsMember(name, account);
                return guest;
            })
            .orElseGet(() -> ShopCustomer.newMember(brand.getId(), brand.getCompanyId(), phone, name, account, now));
        ShopCustomer saved;
        try {
            saved = customerRepository.saveMember(member);
        } catch (DataIntegrityViolationException e) {
            // 같은 아이디·같은 번호 동시 가입
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_SIGNUP_CONFLICT);
        }
        return new CustomerSession(tokenIssuer.issueCustomer(saved.getId(), brand.getId()), CustomerMember.from(saved));
    }

    /**
     * 아이디 없음·비밀번호 틀림은 같은 오류(아이디 존재 여부를 알리지 않음). 5회 연속 실패 시 10분 잠금.
     * 실패 횟수를 저장한 뒤 예외를 던지므로 업무 예외로는 되돌리지 않는다(되돌리면 잠금이 걸리지 않는다).
     */
    @Override
    @Transactional(noRollbackFor = ShopBusinessException.class)
    public CustomerSession login(String slug, String loginId, String password, String clientKey) {
        if (!rateLimiter.tryAcquire(Bucket.CUSTOMER_LOGIN, clientKey)) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_RATE_LIMITED);
        }
        ShopBrand brand = findBrand(slug);
        LocalDateTime now = LocalDateTime.now(clock);
        String normalized = loginId == null ? "" : loginId.strip().toLowerCase(Locale.ROOT);
        String raw = password == null ? "" : password;
        ShopCustomer customer = normalized.isEmpty() ? null
            : customerRepository.findByBrandIdAndLoginId(brand.getId(), normalized)
                .filter(c -> c.isMember() && c.getAccount() != null && c.getAccount().hasPassword()).orElse(null);
        if (customer == null) {
            // 없는 아이디도 해시 비교 시간만큼 걸리게 한다
            passwordHasher.matches(raw, null);
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_LOGIN_FAILED);
        }
        MemberAccount account = customer.getAccount();
        if (account.isLocked(now)) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_LOCKED);
        }
        if (!passwordHasher.matches(raw, account.getPasswordHash())) {
            account.recordLoginFailure(now);
            customerRepository.saveLoginState(customer);
            throw new ShopBusinessException(account.isLocked(now)
                ? ShopErrorCode.CUSTOMER_LOCKED : ShopErrorCode.CUSTOMER_LOGIN_FAILED);
        }
        if (account.recordLoginSuccess()) {
            customerRepository.saveLoginState(customer);
        }
        return new CustomerSession(tokenIssuer.issueCustomer(customer.getId(), brand.getId()), CustomerMember.from(customer));
    }

    /**
     * 휴대폰 인증으로 비밀번호 재설정. 토큰이 유효한지 먼저 확인해 그 번호를 인증한 사람에게만 가입 여부를 알리고,
     * 회원 없음·카카오 전용은 토큰을 소진하지 않고 거부한다(다른 방법으로 넘어갈 때 다시 인증받지 않게).
     * 한 트랜잭션: 저장이 실패하면 토큰 소진도 되돌아간다. 재설정하면 이전 로그인(다른 기기 포함)은 모두 끊긴다.
     */
    @Override
    @Transactional
    public String resetPassword(String slug, String phone, String verificationToken, String newPassword, String clientKey) {
        if (!rateLimiter.tryAcquire(Bucket.CUSTOMER_PASSWORD_RESET, clientKey)) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_RATE_LIMITED);
        }
        ShopBrand brand = findBrand(slug);
        if (!validPassword(newPassword)) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_PASSWORD_INVALID);
        }
        String digits = phone == null ? "" : phone.replaceAll("\\D", "");
        if (!PHONE.matcher(digits).matches()) {
            throw new ShopBusinessException(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        }
        phoneVerification.requireValid(brand.getId(), digits, verificationToken);
        ShopCustomer member = customerRepository.findByBrandIdAndPhone(brand.getId(), digits)
            .filter(c -> c.isMember() && c.getAccount() != null)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_ACCOUNT_NOT_FOUND));
        MemberAccount account = member.getAccount();
        if (account.getLoginId() == null) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_KAKAO_ONLY);
        }
        phoneVerification.consume(brand.getId(), digits, verificationToken);
        account.resetPassword(passwordHasher.hash(newPassword));
        account.revokeTokens(LocalDateTime.now(clock));
        customerRepository.savePassword(member);
        return account.getLoginId();
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerMember me(String slug, CustomerToken token) {
        return CustomerMember.from(tokenResolver.resolve(slug, token));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShopOrder> myOrders(String slug, CustomerToken token) {
        ShopCustomer member = tokenResolver.resolve(slug, token);
        return orderRepository.findRecentByCustomer(member.getBrandId(), member.getId(), MY_ORDERS_LIMIT);
    }

    private void validate(CustomerSignupCommand cmd, String loginId, String phone, String name) {
        boolean valid = LOGIN_ID.matcher(loginId).matches()
            && validPassword(cmd.password())
            && !name.isEmpty() && name.length() <= NAME_MAX
            && PHONE.matcher(phone).matches()
            && cmd.age14Agreed() && cmd.termsAgreed() && cmd.privacyAgreed()
            && cmd.termsVersion() != null && VERSION.matcher(cmd.termsVersion().strip()).matches()
            && cmd.privacyVersion() != null && VERSION.matcher(cmd.privacyVersion().strip()).matches();
        if (!valid) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_SIGNUP_INVALID);
        }
    }

    /** 8~64자, 영문과 숫자를 모두 포함 */
    static boolean validPassword(String password) {
        return password != null && password.length() >= PASSWORD_MIN && password.length() <= PASSWORD_MAX
            && LETTER.matcher(password).find() && DIGIT.matcher(password).find();
    }

    /** 선택 정보 검증. 비운 항목은 null, 형식이 틀리면 가입 정보 오류. */
    static MemberProfile profileOf(CustomerSignupCommand cmd, LocalDate today) {
        return profileOf(cmd.gender(), cmd.ageRange(), cmd.birthday(), cmd.birthyear(), today,
            ShopErrorCode.CUSTOMER_SIGNUP_INVALID);
    }

    static MemberProfile profileOf(String rawGender, String rawAgeRange, String rawBirthday, String rawBirthyear,
                                   LocalDate today, ShopErrorCode invalid) {
        String gender = blankToNull(rawGender);
        String ageRange = blankToNull(rawAgeRange);
        String birthday = blankToNull(rawBirthday);
        String birthyear = blankToNull(rawBirthyear);
        boolean valid = (gender == null || GENDERS.contains(gender))
            && (ageRange == null || AGE_RANGES.contains(ageRange))
            && (birthday == null || validMonthDay(birthday))
            && (birthyear == null || validBirthyear(birthyear, today));
        if (!valid) {
            throw new ShopBusinessException(invalid);
        }
        return new MemberProfile(gender, ageRange, birthday, birthyear);
    }

    private static boolean validMonthDay(String mmdd) {
        if (!MMDD.matcher(mmdd).matches()) {
            return false;
        }
        try {
            // 윤년 생일(0229)도 허용
            MonthDay.of(Integer.parseInt(mmdd.substring(0, 2)), Integer.parseInt(mmdd.substring(2)));
            return true;
        } catch (DateTimeException e) {
            return false;
        }
    }

    private static boolean validBirthyear(String year, LocalDate today) {
        if (!YEAR.matcher(year).matches()) {
            return false;
        }
        int y = Integer.parseInt(year);
        return y >= 1900 && y <= today.getYear() - MIN_AGE;
    }

    private static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v.strip();
    }

    private static String normalizeLoginId(String raw) {
        return raw == null ? "" : raw.strip().toLowerCase(Locale.ROOT);
    }

    private ShopBrand findBrand(String slug) {
        String normalized = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
        return brandRepository.findBySlug(normalized)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));
    }
}
