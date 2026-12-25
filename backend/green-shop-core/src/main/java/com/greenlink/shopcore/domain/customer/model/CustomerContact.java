package com.greenlink.shopcore.domain.customer.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 고객에 직원이 등록해 두는 연락처(#1142). 회사 공용 계정의 담당자·번호를 주문자 추천 목록에 보여 주는 용도다.
 * 번호로 고객을 찾거나 합치지 않는다 — 같은 번호가 여러 고객에 있어도 된다.
 */
public final class CustomerContact {

    public static final int NAME_MAX = 50;
    public static final int MEMO_MAX = 100;
    /** 고객 하나에 등록할 수 있는 연락처 수 */
    public static final int LIMIT_PER_CUSTOMER = 50;
    private static final Pattern PHONE = Pattern.compile("^0\\d{8,10}$");

    private Long id;
    private Long brandId;
    private Long customerId;
    private String name;
    private String phone;
    private String memo;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private CustomerContact() {}

    public static CustomerContact create(Long brandId, Long customerId, String name, String phone, String memo,
                                         LocalDateTime now) {
        CustomerContact c = new CustomerContact();
        c.brandId = brandId;
        c.customerId = customerId;
        c.name = requireName(name);
        c.phone = requirePhone(phone);
        c.memo = optionalMemo(memo);
        c.createdAt = now;
        c.updatedAt = now;
        return c;
    }

    @SuppressWarnings("java:S107")
    public static CustomerContact restore(Long id, Long brandId, Long customerId, String name, String phone,
                                          String memo, LocalDateTime createdAt, LocalDateTime updatedAt) {
        CustomerContact c = new CustomerContact();
        c.id = id;
        c.brandId = brandId;
        c.customerId = customerId;
        c.name = name;
        c.phone = phone;
        c.memo = memo;
        c.createdAt = createdAt;
        c.updatedAt = updatedAt;
        return c;
    }

    /** 고친다. 바뀐 것이 없으면 false(저장하지 않아도 된다) */
    public boolean update(String name, String phone, String memo, LocalDateTime now) {
        String n = requireName(name);
        String p = requirePhone(phone);
        String m = optionalMemo(memo);
        if (n.equals(this.name) && p.equals(this.phone) && Objects.equals(m, this.memo)) {
            return false;
        }
        this.name = n;
        this.phone = p;
        this.memo = m;
        this.updatedAt = now;
        return true;
    }

    private static String requireName(String raw) {
        String v = raw == null ? "" : raw.strip();
        if (v.isEmpty() || v.length() > NAME_MAX) {
            throw invalid();
        }
        return v;
    }

    /** 숫자만 남겨 0으로 시작하는 9~11자리(휴대폰·유선) */
    private static String requirePhone(String raw) {
        String digits = raw == null ? "" : raw.replaceAll("\\D", "");
        if (!PHONE.matcher(digits).matches()) {
            throw invalid();
        }
        return digits;
    }

    private static String optionalMemo(String raw) {
        if (raw == null) {
            return null;
        }
        String v = raw.strip();
        if (v.length() > MEMO_MAX) {
            throw invalid();
        }
        return v.isEmpty() ? null : v;
    }

    private static ShopBusinessException invalid() {
        return new ShopBusinessException(ShopErrorCode.CUSTOMER_CONTACT_INVALID);
    }

    public Long getId() { return id; }
    public Long getBrandId() { return brandId; }
    public Long getCustomerId() { return customerId; }
    public String getName() { return name; }
    public String getPhone() { return phone; }
    public String getMemo() { return memo; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
