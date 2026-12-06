package com.greenlink.shopcore.application.point.usecase;

import com.greenlink.shopcore.application.customerauth.dto.CustomerToken;
import com.greenlink.shopcore.application.point.dto.PointSummary;

/** wreath 회원 본인 포인트 */
public interface CustomerPointUseCase {
    /** 지금 계정 가입 이후 내역만(탈퇴 전 내역은 보이지 않는다) */
    PointSummary myPoints(String slug, CustomerToken token);
}
