package com.greenlink.shopcore.application.ai.port;

public interface SecretCipher {

    String encrypt(String plain);

    /** 변조·다른 마스터 키 등으로 복호화할 수 없으면 ShopBusinessException(AI_UNAVAILABLE). */
    String decrypt(String cipher);
}
