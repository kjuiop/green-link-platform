package com.greenlink.shopcore.application.auth.port;

public interface SignupRateLimiter {

    enum Bucket { SIGNUP, LOOKUP, PASSWORD_SETUP, ORDER_CREATE, ORDER_LOOKUP, AI_READ, AI_INTERPRET, CONVERSATION_LOG, PLACE_SEARCH,
        PHONE_VERIFY_SEND, PHONE_VERIFY_CONFIRM, CUSTOMER_SIGNUP, CUSTOMER_LOGIN,
        CUSTOMER_PASSWORD_RESET, PAYMENT_CONFIRM }

    boolean tryAcquire(Bucket bucket, String clientKey);
}
