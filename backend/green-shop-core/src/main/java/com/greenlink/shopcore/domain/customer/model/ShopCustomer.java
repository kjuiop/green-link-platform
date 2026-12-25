package com.greenlink.shopcore.domain.customer.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * shop 고객. 브랜드별로 휴대폰(숫자만) 하나에 고객 하나.
 * 주문 수·결제 합계는 저장하지 않고 주문에서 계산한다(값이 어긋나지 않게).
 */
public class ShopCustomer {

    public static final int MEMO_MAX = 1000;
    static final String MERGED_MEMO_HEADER = "[번호 변경으로 합친 고객 메모]";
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
    /** 회원만 있다(비회원은 null) */
    private MemberAccount account;
    /** 마지막으로 탈퇴한 시각(탈퇴 후 다시 가입해도 이력으로 남김) */
    private LocalDateTime withdrawnAt;
    /** 거래처 정보(#1095). 직원이 한 번이라도 저장하면 profileUpdatedAt 이 생기고, 그 뒤 주문으로 이름을 바꾸지 않는다 */
    private CustomerProfile profile = CustomerProfile.EMPTY;
    private Long profileUpdatedBy;
    private String profileUpdatedByName;
    private LocalDateTime profileUpdatedAt;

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

    /**
     * 직원이 직접 등록하는 고객(#1095). phone 은 {@link CustomerPhone#normalize} 를 거친 값(유선 가능).
     * 비회원, 최근 주문 없음. 이름 1~50자 필수.
     */
    @SuppressWarnings("java:S107")
    public static ShopCustomer registered(Long brandId, Long companyId, String phone, String name,
                                          CustomerProfile profile, Long adminId, String adminName, LocalDateTime now) {
        ShopCustomer c = new ShopCustomer();
        c.brandId = brandId;
        c.companyId = companyId;
        c.phone = phone;
        c.name = requireName(name);
        c.type = ShopCustomerType.GUEST;
        c.createdAt = now;
        CustomerProfile normalized = profile.normalize();
        normalized.requireSelectable(CustomerProfile.EMPTY);
        c.profile = normalized;
        c.markProfile(adminId, adminName, now);
        return c;
    }

    /** 저장소가 거래처 컬럼을 채울 때 */
    public ShopCustomer withProfile(CustomerProfile profile, Long updatedBy, String updatedByName,
                                    LocalDateTime updatedAt) {
        this.profile = profile == null ? CustomerProfile.EMPTY : profile;
        this.profileUpdatedBy = updatedBy;
        this.profileUpdatedByName = updatedByName;
        this.profileUpdatedAt = updatedAt;
        return this;
    }

    /**
     * 직원의 거래처 정보 수정. 회원은 가입한 이름을 유지(name 무시), 비회원은 이름 1~50자.
     * 화원·이전 결제조건은 지금 값 그대로일 때만 받는다(#1138).
     * 바뀐 항목 이름을 돌려준다(없으면 빈 목록 — 저장하지 않아도 된다).
     */
    public List<String> updateProfile(String name, CustomerProfile next, Long adminId, String adminName,
                                      LocalDateTime now) {
        CustomerProfile normalized = next.normalize();
        normalized.requireSelectable(profile);
        List<String> changes = new ArrayList<>();
        if (!isMember()) {
            String v = requireName(name);
            if (!v.equals(this.name)) {
                changes.add("이름");
                this.name = v;
            }
        }
        changes.addAll(profile.changedLabels(normalized));
        if (!changes.isEmpty()) {
            this.profile = normalized;
            markProfile(adminId, adminName, now);
        }
        return changes;
    }

    private void markProfile(Long adminId, String adminName, LocalDateTime now) {
        this.profileUpdatedBy = adminId;
        this.profileUpdatedByName = adminName;
        this.profileUpdatedAt = now;
    }

    /** 저장소가 계정 컬럼을 채울 때 */
    public ShopCustomer withAccount(MemberAccount account) {
        this.account = account;
        return this;
    }

    public ShopCustomer withWithdrawnAt(LocalDateTime withdrawnAt) {
        this.withdrawnAt = withdrawnAt;
        return this;
    }

    /** 회원 이름 변경(1~50자) */
    public void rename(String name) {
        String v = name == null ? "" : name.strip();
        if (v.isEmpty() || v.length() > NAME_MAX) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_PROFILE_INVALID);
        }
        this.name = v;
    }

    /**
     * 회원 탈퇴: 계정(아이디·비밀번호·카카오·동의·선택 정보)을 지우고 비회원으로 되돌린다.
     * 고객 기록(휴대폰·이름)은 법정 보관 대상인 주문과 함께 남는다.
     */
    public void withdraw(LocalDateTime now) {
        if (!isMember()) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_UNAUTHORIZED);
        }
        this.account = null;
        this.type = ShopCustomerType.GUEST;
        this.withdrawnAt = now;
    }

    /** 이 회원의 유효한 토큰인지: 회원이고, 지금 계정으로 가입한 뒤 발급된 토큰 */
    public boolean acceptsToken(LocalDateTime tokenIssuedAt) {
        return isMember() && account != null && account.acceptsTokenIssuedAt(tokenIssuedAt);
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

    /** 회원 휴대폰 번호 변경(숫자만). 같은 번호 비회원 기록은 먼저 absorbGuest 로 합치고 지운 뒤 부른다. */
    public void changePhone(String newPhone) {
        if (!isMember()) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_UNAUTHORIZED);
        }
        this.phone = newPhone;
    }

    /**
     * 같은 번호 비회원 기록을 이 회원에 합친다(주문 이동은 저장소가 따로). 관리자 메모는 이어 붙이고(최대 길이에서 자름),
     * 최근 주문 시각은 더 늦은 쪽.
     */
    public void absorbGuest(ShopCustomer guest) {
        if (guest.isMember()) {
            throw new IllegalArgumentException("guest only");
        }
        if (guest.lastOrderAt != null && (lastOrderAt == null || guest.lastOrderAt.isAfter(lastOrderAt))) {
            this.lastOrderAt = guest.lastOrderAt;
        }
        if (guest.memo == null || guest.memo.isBlank()) {
            return;
        }
        if (memo == null || memo.isBlank()) {
            this.memo = guest.memo;
            this.memoUpdatedBy = guest.memoUpdatedBy;
            this.memoUpdatedByName = guest.memoUpdatedByName;
            this.memoUpdatedAt = guest.memoUpdatedAt;
            return;
        }
        String merged = memo + "\n\n" + MERGED_MEMO_HEADER + "\n" + guest.memo;
        this.memo = merged.length() > MEMO_MAX ? merged.substring(0, MEMO_MAX) : merged;
    }

    public boolean isMember() {
        return type == ShopCustomerType.MEMBER;
    }

    /**
     * 새 주문: 비회원은 이름을 최근 주문의 보내는 분 이름으로(회원은 가입한 이름, 직원이 거래처 정보를 저장한 고객은 그 이름 유지),
     * 최근 주문 시각 갱신
     */
    public void recordOrder(String ordererName, LocalDateTime now) {
        String trimmed = trimName(ordererName);
        if (!trimmed.isEmpty() && type != ShopCustomerType.MEMBER && profileUpdatedAt == null) {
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

    private static String requireName(String name) {
        String v = name == null ? "" : name.strip();
        if (v.isEmpty() || v.length() > NAME_MAX) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_PROFILE_FIELD_INVALID);
        }
        return v;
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
    public LocalDateTime getWithdrawnAt() { return withdrawnAt; }
    public CustomerProfile getProfile() { return profile; }
    public Long getProfileUpdatedBy() { return profileUpdatedBy; }
    public String getProfileUpdatedByName() { return profileUpdatedByName; }
    public LocalDateTime getProfileUpdatedAt() { return profileUpdatedAt; }
}
