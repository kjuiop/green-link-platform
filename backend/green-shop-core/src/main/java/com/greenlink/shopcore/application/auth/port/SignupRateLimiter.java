package com.greenlink.shopcore.application.auth.port;

public interface SignupRateLimiter {

    enum Bucket { SIGNUP, LOOKUP, PASSWORD_SETUP, ORDER_CREATE, ORDER_LOOKUP }

    boolean tryAcquire(Bucket bucket, String clientKey);
}
