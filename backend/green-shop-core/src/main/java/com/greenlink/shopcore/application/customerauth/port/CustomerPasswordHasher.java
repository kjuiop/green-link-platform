package com.greenlink.shopcore.application.customerauth.port;

public interface CustomerPasswordHasher {
    String hash(String rawPassword);
    boolean matches(String rawPassword, String hash);
}
