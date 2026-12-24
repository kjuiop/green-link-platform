package com.greenlink.shopcore.application.ownproduct.port;

/**
 * 자체 상품 대표 사진 저장소(#1103). 외부(S3) 호출이라 트랜잭션 밖에서 부른다.
 */
public interface ProductPhotoStorage {

    /** 이미지를 줄여(JPEG) 저장하고 key 를 돌려준다. 이미지가 아니면 SHOP_PRODUCT_005, 저장소 없음·실패는 SHOP_PRODUCT_006 */
    String store(Long brandId, byte[] content);

    void delete(String key);

    /** 화면에서 쓰는 주소. key 가 null 이면 null */
    String urlOf(String key);
}
