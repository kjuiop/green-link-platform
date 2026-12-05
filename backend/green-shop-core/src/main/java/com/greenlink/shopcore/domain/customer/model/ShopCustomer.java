package com.greenlink.shopcore.domain.customer.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.time.LocalDateTime;

/**
 * shop 고객. 브랜드별로 휴대폰(숫자만) 하나에 고객 하나.
 * 주문 수·결제 합계는 저장하지 않고 주문에서 계산한다(값이 어긋나지 않게).
 */
public class ShopCustomer {

    public static final int MEMO_MAX = 1000;
    private static final int NAME_MAX = 50;

    private Long id;
    private Long brandId;
    private Long companyId;
    private String phone;
    private String name;
    private ShopCustomerType type;
    private String memo;
    private Long memoUpdatedBy;
    private String memoUpdatedByName;
    private LocalDateTime memoUpdatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime lastOrderAt;
    /** 일반 가입 회원만 있다(비회원·카카오 간편로그인은 null) */
    private MemberAccount account;

    private ShopCustomer() {}

    /** 첫 주문으로 만드는 비회원 고객. phone 은 숫자만(주문 정규화 후 값). */
    public static ShopCustomer guest(Long brandId, Long companyId, String phone, String name, LocalDateTime now) {
        ShopCustomer c = new ShopCustomer();
        c.brandId = brandId;
        c.companyId = companyId;
        c.phone = phone;
        c.name = trimName(name);
        c.type = ShopCustomerType.GUEST;
        c.createdAt = now;
        c.lastOrderAt = now;
        return c;
    }

    @SuppressWarnings("java:S107")
    public static ShopCustomer restore(Long id, Long brandId, Long companyId, String phone, String name,
                                       ShopCustomerType type, String memo, Long memoUpdatedBy,
                                       String memoUpdatedByName, LocalDateTime memoUpdatedAt,
                                       LocalDateTime createdAt, LocalDateTime lastOrderAt) {
        ShopCustomer c = new ShopCustomer();
        c.id = id;
        c.brandId = brandId;
        c.companyId = companyId;
        c.phone = phone;
        c.name = name;
        c.type = type;
        c.memo = memo;
        c.memoUpdatedBy = memoUpdatedBy;
        c.memoUpdatedByName = memoUpdatedByName;
        c.memoUpdatedAt = memoUpdatedAt;
        c.createdAt = createdAt;
        c.lastOrderAt = lastOrderAt;
        return c;
    }

    /** 일반 가입으로 처음 만드는 회원(같은 번호 고객이 없을 때) */
    public static ShopCustomer newMember(Long brandId, Long companyId, String phone, String name, MemberAccount account,
                                         LocalDateTime now) {
        ShopCustomer c = new ShopCustomer();
        c.brandId = brandId;
        c.companyId = companyId;
        c.phone = phone;
        c.name = trimName(name);
        c.type = ShopCustomerType.MEMBER;
        c.account = account;
        c.createdAt = now;
        return c;
    }

    /** 저장소가 계정 컬럼을 채울 때 */
    public ShopCustomer withAccount(MemberAccount account) {
        this.account = account;
        return this;
    }

    /** 같은 번호 비회원 기록을 회원으로 전환한다(이전 주문은 그대로 이 고객에 연결). 이미 회원이면 거부. */
    public void joinAsMember(String name, MemberAccount account) {
        if (type == ShopCustomerType.MEMBER) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_ALREADY_MEMBER);
        }
        String trimmed = trimName(name);
        if (!trimmed.isEmpty()) {
            this.name = trimmed;
        }
        this.type = ShopCustomerType.MEMBER;
        this.account = account;
    }

    /**
     * 카카오로 로그인한 같은 번호 고객: 비회원이면 회원 전환, 일반 가입 회원이면 카카오 연결.
     * 이미 다른 카카오 계정이 연결된 번호면 거부.
     */
    public void joinWithKakao(String name, MemberAccount kakaoAccount) {
        if (type != ShopCustomerType.MEMBER || account == null) {
            String trimmed = trimName(name);
            if (!trimmed.isEmpty()) {
                this.name = trimmed;
            }
            this.type = ShopCustomerType.MEMBER;
            this.account = kakaoAccount;
            return;
        }
        if (!account.linkKakao(kakaoAccount.getKakaoId())) {
            throw new ShopBusinessException(ShopErrorCode.KAKAO_ALREADY_LINKED);
        }
    }

    public boolean isMember() {
        return type == ShopCustomerType.MEMBER;
    }

    /** 새 주문: 비회원은 이름을 최근 주문의 보내는 분 이름으로(회원은 가입한 이름 유지), 최근 주문 시각 갱신 */
    public void recordOrder(String ordererName, LocalDateTime now) {
        String trimmed = trimName(ordererName);
        if (!trimmed.isEmpty() && type != ShopCustomerType.MEMBER) {
            this.name = trimmed;
        }
        if (lastOrderAt == null || now.isAfter(lastOrderAt)) {
            this.lastOrderAt = now;
        }
    }

    /** 관리자 메모. 앞뒤 공백 정리, 비우면 지운다. 1,000자 초과는 거부. */
    public void updateMemo(String raw, Long adminId, String adminName, LocalDateTime now) {
        String v = raw == null ? "" : raw.strip();
        if (v.length() > MEMO_MAX) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_MEMO_INVALID);
        }
        this.memo = v.isEmpty() ? null : v;
        this.memoUpdatedBy = adminId;
        this.memoUpdatedByName = adminName;
        this.memoUpdatedAt = now;
    }

    private static String trimName(String name) {
        String v = name == null ? "" : name.trim();
        return v.length() > NAME_MAX ? v.substring(0, NAME_MAX) : v;
    }

    public Long getId() { return id; }
    public Long getBrandId() { return brandId; }
    public Long getCompanyId() { return companyId; }
    public String getPhone() { return phone; }
    public String getName() { return name; }
    public ShopCustomerType getType() { return type; }
    public String getMemo() { return memo; }
    public Long getMemoUpdatedBy() { return memoUpdatedBy; }
    public String getMemoUpdatedByName() { return memoUpdatedByName; }
    public LocalDateTime getMemoUpdatedAt() { return memoUpdatedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getLastOrderAt() { return lastOrderAt; }
    public MemberAccount getAccount() { return account; }
}
