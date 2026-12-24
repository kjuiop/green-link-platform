package com.greenlink.core.application.shopservice.dto;

/** shop 에 돌려주는 배송완료 사진(#1123). photoType: STORE(매장)·SITE(현장). */
public record ShopOrderPhotoResult(
        Long id,
        String photoUrl,
        String photoType,
        boolean sendToCustomer,
        String uploadedAt
) {}
