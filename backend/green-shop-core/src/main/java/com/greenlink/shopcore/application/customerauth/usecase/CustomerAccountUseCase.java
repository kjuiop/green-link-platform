package com.greenlink.shopcore.application.customerauth.usecase;

import com.greenlink.shopcore.application.customerauth.dto.CustomerMember;
import com.greenlink.shopcore.application.customerauth.dto.CustomerProfileUpdate;
import com.greenlink.shopcore.application.customerauth.dto.CustomerToken;

/** 로그인한 회원 본인의 내 정보 수정·비밀번호 변경·탈퇴 */
public interface CustomerAccountUseCase {
    CustomerMember updateProfile(String slug, CustomerToken token, CustomerProfileUpdate update);

    /**
     * 현재 비밀번호 확인 후 변경. 카카오로만 가입했으면 CUSTOMER_KAKAO_ONLY.
     * 이전 토큰은 모두 무효가 되므로(다른 기기 로그아웃) 지금 기기용 새 액세스 토큰을 돌려준다.
     */
    String changePassword(String slug, CustomerToken token, String currentPassword, String newPassword, String clientKey);

    /** 탈퇴. 비밀번호가 있는 회원은 현재 비밀번호 필요, 카카오 전용 회원은 로그인 토큰만으로 */
    void withdraw(String slug, CustomerToken token, String password, String clientKey);
}
