package com.greenlink.shop.adapter.out.crypto;

import com.greenlink.shopcore.application.customerauth.port.CustomerPasswordHasher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class BCryptCustomerPasswordHasher implements CustomerPasswordHasher {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    /** 없는 아이디 로그인도 실제 비교와 비슷한 시간이 걸리게 쓰는 해시 */
    private final String dummyHash = encoder.encode("dummy-password-for-timing");

    @Override
    public String hash(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    @Override
    public boolean matches(String rawPassword, String hash) {
        if (hash == null) {
            encoder.matches(rawPassword == null ? "" : rawPassword, dummyHash);
            return false;
        }
        return rawPassword != null && encoder.matches(rawPassword, hash);
    }
}
