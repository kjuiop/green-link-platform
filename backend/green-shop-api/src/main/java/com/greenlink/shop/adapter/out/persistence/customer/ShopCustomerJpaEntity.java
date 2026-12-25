package com.greenlink.shop.adapter.out.persistence.customer;

import com.greenlink.shopcore.domain.customer.model.CashReceiptType;
import com.greenlink.shopcore.domain.customer.model.CustomerProfile;
import com.greenlink.shopcore.domain.customer.model.MemberAccount;
import com.greenlink.shopcore.domain.customer.model.MemberConsent;
import com.greenlink.shopcore.domain.customer.model.MemberProfile;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerType;
import com.greenlink.shopcore.domain.order.model.PaymentTerms;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

@Entity
@Table(name = "shop_customers",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_shop_customers_brand_phone", columnNames = {"brand_id", "phone"}),
        @UniqueConstraint(name = "uk_shop_customers_brand_login_id", columnNames = {"brand_id", "login_id"}),
        @UniqueConstraint(name = "uk_shop_customers_brand_kakao_id", columnNames = {"brand_id", "kakao_id"})},
    indexes = {
        @Index(name = "idx_shop_customers_brand_last_order", columnList = "brand_id, last_order_at"),
        @Index(name = "idx_shop_customers_brand_biz_no", columnList = "brand_id, biz_no")})
public class ShopCustomerJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    /** 숫자만 */
    @Column(nullable = false, length = 20)
    private String phone;

    @Column(nullable = false, length = 50)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "VARCHAR(20) NOT NULL")
    private ShopCustomerType type;

    @Column(length = ShopCustomer.MEMO_MAX)
    private String memo;

    @Column(name = "memo_updated_by")
    private Long memoUpdatedBy;

    @Column(name = "memo_updated_by_name", length = 50)
    private String memoUpdatedByName;

    @Column(name = "memo_updated_at")
    private LocalDateTime memoUpdatedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "last_order_at")
    private LocalDateTime lastOrderAt;

    // 일반 가입 회원 계정(비회원·카카오 회원은 null). 아이디는 소문자
    @Column(name = "login_id", length = 20)
    private String loginId;

    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    /** 카카오 회원번호(카카오 간편로그인) */
    @Column(name = "kakao_id", length = 30)
    private String kakaoId;

    @Column(length = 10)
    private String gender;

    @Column(name = "age_range", length = 10)
    private String ageRange;

    /** MMDD */
    @Column(length = 4)
    private String birthday;

    @Column(length = 4)
    private String birthyear;

    @Column(name = "terms_version", length = 20)
    private String termsVersion;

    @Column(name = "privacy_version", length = 20)
    private String privacyVersion;

    @Column(name = "agreed_at")
    private LocalDateTime agreedAt;

    @Column(name = "optional_agreed_at")
    private LocalDateTime optionalAgreedAt;

    @Column(name = "marketing_agreed", nullable = false, columnDefinition = "TINYINT(1) DEFAULT 0")
    private boolean marketingAgreed;

    @Column(name = "marketing_agreed_at")
    private LocalDateTime marketingAgreedAt;

    @Column(name = "joined_at")
    private LocalDateTime joinedAt;

    @Column(name = "failed_login_count", nullable = false, columnDefinition = "INT DEFAULT 0")
    private int failedLoginCount;

    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    /** 마지막 탈퇴 시각(재가입해도 이력으로 남김) */
    @Column(name = "withdrawn_at")
    private LocalDateTime withdrawnAt;

    /** 이 시각 이전에 발급된 회원 토큰은 무효(비밀번호 변경·재설정) */
    @Column(name = "tokens_revoked_at")
    private LocalDateTime tokensRevokedAt;

    /** 포인트 잔액. 엔티티 저장으로는 쓰지 않고 조건부 원자 갱신(ShopPointPersistenceAdapter)으로만 바꾼다. */
    @Column(name = "point_balance", nullable = false, insertable = false, updatable = false,
        columnDefinition = "BIGINT NOT NULL DEFAULT 0")
    private long pointBalance;

    /** 거래처 정보(#1095). 기존 행은 기본값 PERSONAL */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "VARCHAR(20) NOT NULL DEFAULT 'PERSONAL'")
    private ShopCustomerSegment segment = ShopCustomerSegment.PERSONAL;

    @Column(name = "company_name", length = 100)
    private String companyName;

    @Column(name = "contact_name", length = 50)
    private String contactName;

    @Column(name = "biz_no", length = 10)
    private String bizNo;

    @Column(length = 100)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_terms", length = 20)
    private PaymentTerms paymentTerms;

    /** 사업장 우편번호·주소·상세주소·업태·종목(#1138) */
    @Column(name = "postal_code", length = 5)
    private String postalCode;

    @Column(name = "biz_address", length = 200)
    private String bizAddress;

    @Column(name = "biz_address_detail", length = 100)
    private String bizAddressDetail;

    @Column(name = "biz_type", length = 50)
    private String bizType;

    @Column(name = "biz_item", length = 50)
    private String bizItem;

    /** 결제조건이 현금영수증일 때만: 소득공제(휴대폰)·지출증빙(사업자번호), 숫자만 */
    @Enumerated(EnumType.STRING)
    @Column(name = "cash_receipt_type", length = 20)
    private CashReceiptType cashReceiptType;

    @Column(name = "cash_receipt_number", length = 11)
    private String cashReceiptNumber;

    @Column(name = "profile_updated_by")
    private Long profileUpdatedBy;

    @Column(name = "profile_updated_by_name", length = 50)
    private String profileUpdatedByName;

    @Column(name = "profile_updated_at")
    private LocalDateTime profileUpdatedAt;

    protected ShopCustomerJpaEntity() {}

    static ShopCustomerJpaEntity from(ShopCustomer c) {
        ShopCustomerJpaEntity e = new ShopCustomerJpaEntity();
        e.brandId = c.getBrandId();
        e.companyId = c.getCompanyId();
        e.phone = c.getPhone();
        e.createdAt = c.getCreatedAt();
        e.applyOrder(c);
        e.applyMemo(c);
        e.applyMember(c);
        e.applyProfile(c);
        return e;
    }

    /** 회원 가입: 유형·이름·계정(동의·선택 정보 포함) */
    void applyMember(ShopCustomer c) {
        this.name = c.getName();
        this.type = c.getType();
        MemberAccount a = c.getAccount();
        if (a == null) {
            return;
        }
        this.loginId = a.getLoginId();
        this.passwordHash = a.getPasswordHash();
        this.kakaoId = a.getKakaoId();
        MemberProfile p = a.getProfile();
        this.gender = p.gender();
        this.ageRange = p.ageRange();
        this.birthday = p.birthday();
        this.birthyear = p.birthyear();
        MemberConsent consent = a.getConsent();
        this.termsVersion = consent.termsVersion();
        this.privacyVersion = consent.privacyVersion();
        this.agreedAt = consent.agreedAt();
        this.optionalAgreedAt = consent.optionalAgreedAt();
        this.marketingAgreed = consent.marketingAgreed();
        this.marketingAgreedAt = consent.marketingAgreedAt();
        this.joinedAt = a.getJoinedAt();
        this.tokensRevokedAt = a.getTokensRevokedAt();
        applyLoginState(c);
    }

    /** 탈퇴: 계정·동의·선택 정보를 모두 지우고 비회원으로 */
    void applyWithdrawal(ShopCustomer c) {
        this.type = c.getType();
        this.withdrawnAt = c.getWithdrawnAt();
        this.loginId = null;
        this.passwordHash = null;
        this.kakaoId = null;
        this.gender = null;
        this.ageRange = null;
        this.birthday = null;
        this.birthyear = null;
        this.termsVersion = null;
        this.privacyVersion = null;
        this.agreedAt = null;
        this.optionalAgreedAt = null;
        this.marketingAgreed = false;
        this.marketingAgreedAt = null;
        this.joinedAt = null;
        this.failedLoginCount = 0;
        this.lockedUntil = null;
        this.tokensRevokedAt = null;
    }

    /** 휴대폰 번호 변경: 번호, 합친 비회원의 메모·최근 주문, 토큰 무효 시각 */
    void applyPhone(ShopCustomer c) {
        this.phone = c.getPhone();
        this.lastOrderAt = c.getLastOrderAt();
        applyMemo(c);
        MemberAccount a = c.getAccount();
        if (a != null) {
            this.tokensRevokedAt = a.getTokensRevokedAt();
        }
    }

    void applyPassword(ShopCustomer c) {
        MemberAccount a = c.getAccount();
        if (a != null) {
            this.passwordHash = a.getPasswordHash();
            this.tokensRevokedAt = a.getTokensRevokedAt();
        }
        applyLoginState(c);
    }

    void applyLoginState(ShopCustomer c) {
        MemberAccount a = c.getAccount();
        if (a != null) {
            this.failedLoginCount = a.getFailedLoginCount();
            this.lockedUntil = a.getLockedUntil();
        }
    }

    /** 주문 정보(이름·유형·최근 주문)만 반영 */
    void applyOrder(ShopCustomer c) {
        this.name = c.getName();
        this.type = c.getType();
        this.lastOrderAt = c.getLastOrderAt();
    }

    /** 직원의 거래처 정보 저장: 이름·거래처 컬럼·수정자 */
    void applyProfile(ShopCustomer c) {
        this.name = c.getName();
        CustomerProfile p = c.getProfile();
        this.segment = p.segment();
        this.companyName = p.companyName();
        this.contactName = p.contactName();
        this.bizNo = p.bizNo();
        this.email = p.email();
        this.paymentTerms = p.paymentTerms();
        this.postalCode = p.postalCode();
        this.bizAddress = p.bizAddress();
        this.bizAddressDetail = p.bizAddressDetail();
        this.bizType = p.bizType();
        this.bizItem = p.bizItem();
        this.cashReceiptType = p.cashReceiptType();
        this.cashReceiptNumber = p.cashReceiptNumber();
        this.profileUpdatedBy = c.getProfileUpdatedBy();
        this.profileUpdatedByName = c.getProfileUpdatedByName();
        this.profileUpdatedAt = c.getProfileUpdatedAt();
    }

    void applyMemo(ShopCustomer c) {
        this.memo = c.getMemo();
        this.memoUpdatedBy = c.getMemoUpdatedBy();
        this.memoUpdatedByName = c.getMemoUpdatedByName();
        this.memoUpdatedAt = c.getMemoUpdatedAt();
    }

    ShopCustomer toDomain() {
        ShopCustomer c = ShopCustomer.restore(id, brandId, companyId, phone, name, type, memo, memoUpdatedBy,
            memoUpdatedByName, memoUpdatedAt, createdAt, lastOrderAt).withWithdrawnAt(withdrawnAt)
            .withProfile(new CustomerProfile(segment == null ? ShopCustomerSegment.PERSONAL : segment, companyName,
                contactName, bizNo, email, paymentTerms, postalCode, bizAddress, bizAddressDetail, bizType, bizItem,
                cashReceiptType, cashReceiptNumber), profileUpdatedBy, profileUpdatedByName, profileUpdatedAt);
        if (loginId == null && kakaoId == null) {
            return c;
        }
        return c.withAccount(new MemberAccount(loginId, passwordHash, kakaoId,
            new MemberProfile(gender, ageRange, birthday, birthyear),
            new MemberConsent(termsVersion, privacyVersion, agreedAt, optionalAgreedAt, marketingAgreed, marketingAgreedAt),
            joinedAt, failedLoginCount, lockedUntil).withTokensRevokedAt(tokensRevokedAt));
    }
}
