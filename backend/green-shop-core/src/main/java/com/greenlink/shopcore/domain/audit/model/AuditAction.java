package com.greenlink.shopcore.domain.audit.model;

/** 감사 로그 행위(#1068). label 은 화면 표시용. */
public enum AuditAction {
    MEMBER_CREATE("관리자 생성"),
    MEMBER_APPROVE("관리자 승인"),
    MEMBER_REJECT("관리자 거절"),
    MEMBER_ROLE("관리자 역할 변경"),
    MEMBER_BRANDS("관리자 브랜드 배정"),
    MEMBER_SUSPEND("관리자 정지"),
    MEMBER_RESUME("관리자 재개"),
    MEMBER_REMOVE("관리자 삭제"),
    MEMBER_ONURIM_ACCESS("관리자 온우림 권한"),
    MEMBER_PASSWORD_REISSUE("비밀번호 설정 링크 재발급"),
    BRAND_CREATE("브랜드 생성"),
    BRAND_RENAME("브랜드 이름 변경"),
    BRAND_SLUG("브랜드 주소 변경"),
    BRAND_DELETE("브랜드 삭제"),
    MENU_CREATE("메뉴 추가"),
    MENU_UPDATE("메뉴 수정"),
    MENU_DELETE("메뉴 삭제"),
    MENU_REORDER("메뉴 순서 변경"),
    SITE_SETTING_PUT("사이트 설정 변경"),
    AI_SETTING_PUT("AI 설정 저장"),
    AI_SETTING_DELETE("AI 설정 삭제"),
    SALE_PRICE_UPDATE("판매가 변경"),
    SALE_PRICE_BULK("판매가 일괄 변경"),
    CUSTOMER_MEMO("고객 메모 변경"),
    CUSTOMER_REGISTER("고객 등록"),
    CUSTOMER_UPDATE("고객 정보 수정"),
    CUSTOMER_CONTACT("고객 연락처 변경"),
    PRODUCT_CREATE("자체 상품 등록"),
    PRODUCT_UPDATE("자체 상품 수정"),
    PRODUCT_ACTIVE("자체 상품 사용 변경"),
    PRODUCT_PHOTO("자체 상품 사진 변경"),
    ORDER_RETRY_ONURIM("주문 온우림 재발주"),
    ORDER_TEST_PAYMENT("주문 테스트 결제"),
    ORDER_REASSIGN_ONURIM("주문 다른 수주사로 재발주"),
    ORDER_CREATE("주문 접수"),
    ORDER_CHECK("주문 확인"),
    ORDER_STATUS_CHANGE("주문 상태 변경"),
    ORDER_UPDATE("주문 수정"),
    ORDER_EVIDENCE("주문 증빙 처리"),
    ORDER_DISPATCH("온우림 발주 확정"),
    DEPOSIT_CREATE("입금 등록"),
    DEPOSIT_ALLOCATE("입금 배분"),
    DEPOSIT_RELEASE("입금 배분 해제"),
    DEPOSIT_CANCEL("입금 취소"),
    DEPOSIT_REFUND("입금 환불 기록"),
    DEPOSIT_REFUND_CANCEL("입금 환불 취소"),
    DEPOSIT_CUSTOMER_ASSIGN("입금 고객 지정"),
    DEPOSIT_PREPAID_USE("선수금 사용"),
    BRAND_BUSINESS_INFO_UPDATE("브랜드 사업체 정보 변경"),
    ONURIM_APPLICATION_APPROVE("온우림 이용 신청 승인"),
    ONURIM_APPLICATION_REJECT("온우림 이용 신청 반려");

    private final String label;

    AuditAction(String label) { this.label = label; }

    public String label() { return label; }
}
