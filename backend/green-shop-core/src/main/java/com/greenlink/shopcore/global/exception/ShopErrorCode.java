package com.greenlink.shopcore.global.exception;

public enum ShopErrorCode implements ErrorCode {

    AUTH_INVALID_CREDENTIALS(401, "SHOP_AUTH_001", "아이디 또는 비밀번호가 올바르지 않습니다."),
    AUTH_ACCOUNT_INACTIVE(403, "SHOP_AUTH_002", "사용할 수 없는 계정입니다."),
    AUTH_UPSTREAM_UNAVAILABLE(503, "SHOP_AUTH_003", "계정 확인 서버에 연결할 수 없습니다. 잠시 후 다시 시도해주세요."),
    AUTH_PASSWORD_NOT_SET(403, "SHOP_AUTH_004", "비밀번호가 아직 설정되지 않은 계정입니다. 비밀번호를 설정해주세요."),
    AUTH_PASSWORD_SETUP_FAILED(400, "SHOP_AUTH_005", "설정할 수 없습니다. 아이디·휴대폰 번호·설정 기간을 확인해주세요."),
    AUTH_PASSWORD_SETUP_NOT_PENDING(409, "SHOP_AUTH_006", "이미 비밀번호가 설정된 계정입니다."),
    ACCESS_ALREADY_REQUESTED(409, "SHOP_ACCESS_001", "이미 접근 신청했거나 승인된 계정입니다."),
    ACCESS_INVALID_TRANSITION(409, "SHOP_ACCESS_002", "처리할 수 없는 상태입니다."),
    ACCESS_REJECT_REASON_REQUIRED(400, "SHOP_ACCESS_003", "거절 사유를 입력해주세요."),
    ACCESS_NOT_REQUIRED(409, "SHOP_ACCESS_004", "접근 신청이 필요 없는 계정입니다."),
    ADMIN_REQUEST_NOT_FOUND(404, "SHOP_ACCESS_005", "신청 내역을 찾을 수 없습니다."),
    ACCESS_COMPANY_REQUIRED(409, "SHOP_ACCESS_006", "소속 회사가 있어야 접근 신청을 할 수 있습니다."),
    ACCESS_ROLE_NOT_ASSIGNABLE(400, "SHOP_ACCESS_007", "신청하거나 부여할 수 없는 역할입니다."),
    ACCESS_FIRST_MEMBER_MUST_BE_PARTNER(400, "SHOP_ACCESS_008", "회사의 첫 승인 멤버는 파트너 관리자여야 합니다."),
    ACCESS_ROLE_EXCEEDS_REQUEST(400, "SHOP_ACCESS_009", "신청한 역할보다 높은 역할로 승인할 수 없습니다."),
    ACCESS_COMPANY_MISMATCH(409, "SHOP_ACCESS_010", "이미 다른 회사에 소속된 계정입니다."),
    BRAND_NOT_FOUND(404, "SHOP_BRAND_001", "브랜드를 찾을 수 없습니다."),
    ACCESS_MANAGE_FORBIDDEN(403, "SHOP_ACCESS_012", "해당 구성원을 관리할 권한이 없습니다."),
    MEMBER_NOT_APPROVED(409, "SHOP_MEMBER_001", "승인된 구성원만 처리할 수 있습니다."),
    MEMBER_BRAND_REQUIRED(400, "SHOP_MEMBER_002", "브랜드 관리자는 브랜드를 1개 이상 지정해야 합니다."),
    MEMBER_BRAND_INVALID(400, "SHOP_MEMBER_003", "지정할 수 없는 브랜드입니다."),
    MEMBER_LAST_PARTNER(409, "SHOP_MEMBER_004", "회사의 마지막 파트너 관리자는 삭제·강등·중지할 수 없습니다."),
    BRAND_ACCESS_DENIED(403, "SHOP_BRAND_002", "해당 브랜드에 접근할 권한이 없습니다."),
    BRAND_NAME_INVALID(400, "SHOP_BRAND_003", "브랜드 이름은 1~100자로 입력해주세요."),
    BRAND_NAME_DUPLICATED(409, "SHOP_BRAND_004", "이미 같은 이름의 브랜드가 있습니다."),
    BRAND_COMPANY_REQUIRED(400, "SHOP_BRAND_005", "브랜드를 만들 회사를 지정해주세요."),
    BRAND_SLUG_INVALID(400, "SHOP_BRAND_006", "주소(slug)는 영문 소문자·숫자·하이픈으로 3~50자로 입력해주세요."),
    BRAND_SLUG_DUPLICATED(409, "SHOP_BRAND_007", "이미 사용 중인 주소(slug)입니다."),
    SALE_SETTING_NOT_FOUND(404, "SHOP_SALE_001", "판매 설정을 찾을 수 없습니다."),
    SALE_SETTING_SALE_PRICE_INVALID(400, "SHOP_SALE_002", "판매금액은 0보다 커야 합니다."),
    SALE_SETTING_SALE_PRICE_REQUIRED(400, "SHOP_SALE_003", "판매금액을 입력해야 노출할 수 있습니다."),
    SALE_SETTING_SYNC_RUNNING(409, "SHOP_SALE_004", "동기화가 이미 진행 중입니다. 잠시 후 다시 시도해주세요."),
    SALE_SETTING_CATALOG_UNAVAILABLE(503, "SHOP_SALE_005", "온우림 상품 목록을 가져올 수 없습니다. 잠시 후 다시 시도해주세요."),
    SALE_SETTING_BULK_INVALID(400, "SHOP_SALE_006", "일괄 마진 입력값을 확인해주세요. (대상은 수주사 또는 상품 선택 중 하나, 값은 0보다 커야 합니다.)"),
    SALE_SETTING_CONFLICT(409, "SHOP_SALE_007", "다른 변경과 동시에 저장되어 반영하지 못했습니다. 목록을 새로고침한 뒤 다시 시도해주세요."),
    SALE_SETTING_REVERSE_MARGIN(400, "SHOP_SALE_008", "판매금액이 온우림 가격 이하(역마진)인 상품은 노출할 수 없습니다."),
    SIGNUP_RATE_LIMITED(429, "SHOP_SIGNUP_001", "요청이 너무 많습니다. 잠시 후 다시 시도해주세요."),
    SIGNUP_LOGIN_ID_DUPLICATED(409, "SHOP_SIGNUP_002", "이미 사용 중인 아이디입니다."),
    SIGNUP_BUSINESS_NO_REGISTERED(409, "SHOP_SIGNUP_003", "이미 등록된 사업자번호입니다."),
    SIGNUP_INVALID_INPUT(400, "SHOP_SIGNUP_004", "입력값을 확인해주세요."),
    MEMBER_COMPANY_REQUIRED(400, "SHOP_MEMBER_005", "계정을 만들 회사를 지정해주세요."),
    ONURIM_ALREADY_ENABLED(409, "SHOP_ONURIM_001", "이미 온우림을 이용 중인 회사입니다."),
    ONURIM_APPLICATION_ALREADY_PENDING(409, "SHOP_ONURIM_002", "심사 중인 신청이 이미 있습니다."),
    ONURIM_APPLICATION_INVALID(400, "SHOP_ONURIM_003", "신청 내용을 확인해주세요. (이용 유형, 연락처, 주소는 필수입니다.)"),
    ONURIM_DOCUMENT_REQUIRED(400, "SHOP_ONURIM_004", "사업자등록증 사본과 통장 사본 중 등록되지 않은 서류를 첨부해주세요."),
    ONURIM_DOCUMENT_NOT_ALLOWED(400, "SHOP_ONURIM_005", "이미 등록된 서류는 다시 첨부할 수 없습니다. 화면을 새로고침해주세요."),
    ONURIM_DOCUMENT_INVALID(400, "SHOP_ONURIM_006", "이미지(JPG, PNG, WEBP, GIF, HEIC) 또는 PDF 파일만, 10MB 이하로 첨부할 수 있습니다."),
    ONURIM_DOCUMENT_UPLOAD_FAILED(502, "SHOP_ONURIM_007", "서류 업로드에 실패했습니다. 잠시 후 다시 시도해주세요."),
    ONURIM_COMPANY_NOT_ENABLED(409, "SHOP_ONURIM_008", "온우림 이용이 승인된 회사만 접근을 설정할 수 있습니다."),
    ONURIM_ACCESS_NOT_ALLOWED(400, "SHOP_ONURIM_009", "온우림 접근을 변경할 수 없는 계정입니다."),
    MEMBER_SELF_SUSPEND(409, "SHOP_MEMBER_006", "본인 계정은 중지할 수 없습니다."),
    MEMBER_NOT_SUSPENDED(409, "SHOP_MEMBER_007", "중지된 구성원만 재개할 수 있습니다."),
    MENU_NOT_FOUND(404, "SHOP_MENU_001", "메뉴를 찾을 수 없습니다."),
    MENU_INVALID(400, "SHOP_MENU_002", "메뉴 입력값을 확인해주세요. (이름 1~100자, 주소는 /로 시작, 항목은 역할 1개 이상, 그룹 아래에는 그룹을 둘 수 없습니다.)"),
    MENU_PROTECTED(409, "SHOP_MENU_003", "메뉴 관리 화면은 삭제하거나 슈퍼관리자 접근을 제거할 수 없습니다."),
    MENU_HAS_CHILDREN(409, "SHOP_MENU_004", "하위 메뉴가 있는 그룹은 삭제할 수 없습니다. 하위 메뉴를 먼저 옮기거나 삭제해주세요."),
    ORDER_INFO_INVALID(400, "SHOP_ORDER_001", "주문자·받는 분 정보를 확인해주세요. (이름·주소는 필수, 휴대폰은 올바른 번호여야 합니다.)"),
    ORDER_ITEM_INVALID(400, "SHOP_ORDER_002", "주문 상품을 확인해주세요. (1~10개 상품, 수량은 1~99, 같은 상품은 한 번만 담을 수 있습니다.)"),
    ORDER_PRODUCT_NOT_AVAILABLE(400, "SHOP_ORDER_003", "주문할 수 없는 상품이 포함되어 있습니다. 상품 목록을 새로고침해주세요."),
    ORDER_VENDOR_MIXED(400, "SHOP_ORDER_004", "한 번에 하나의 업체 상품만 주문할 수 있습니다."),
    ORDER_DELIVERY_AT_INVALID(400, "SHOP_ORDER_005", "배송 일시는 지금부터 최소 3시간 이후로 입력해주세요. (꽃집 준비·배송 시간)"),
    ORDER_RATE_LIMITED(429, "SHOP_ORDER_006", "요청이 너무 많습니다. 잠시 후 다시 시도해주세요."),
    ORDER_NOT_FOUND(404, "SHOP_ORDER_007", "주문을 찾을 수 없습니다. 주문번호와 휴대폰 번호를 확인해주세요."),
    ORDER_MANAGE_NOT_FOUND(404, "SHOP_ORDER_008", "주문을 찾을 수 없습니다."),
    ORDER_TEST_PAYMENT_DISABLED(403, "SHOP_ORDER_009", "테스트 결제 처리를 할 수 없습니다. (슈퍼관리자·개발 서버 전용)"),
    ORDER_STATE_INVALID(409, "SHOP_ORDER_010", "지금 상태에서는 처리할 수 없는 주문입니다."),
    ORDER_MANAGE_FORBIDDEN(403, "SHOP_ORDER_011", "슈퍼관리자만 처리할 수 있습니다."),
    AI_INPUT_INVALID(400, "SHOP_AI_001", "읽을 문구를 1~2,000자로 입력해주세요."),
    AI_RATE_LIMITED(429, "SHOP_AI_002", "요청이 너무 많습니다. 잠시 후 다시 시도해주세요."),
    AI_UNAVAILABLE(503, "SHOP_AI_003", "문구를 읽는 중 문제가 생겼습니다. 직접 입력하거나 잠시 후 다시 시도해주세요."),
    AI_NOT_CONFIGURED(503, "SHOP_AI_004", "문구 자동 읽기를 사용할 수 없습니다. 직접 입력해주세요."),
    AI_SETTING_FORBIDDEN(403, "SHOP_AI_005", "AI 설정을 관리할 권한이 없습니다."),
    AI_KEY_INVALID(400, "SHOP_AI_006", "API 키를 확인해주세요. (sk-ant- 로 시작하는 Anthropic 키)"),
    AI_MODEL_INVALID(400, "SHOP_AI_007", "모델 이름을 확인해주세요. (영문·숫자·.·-·_ 100자 이내)"),
    AI_CREDIT_LOW(503, "SHOP_AI_008", "Anthropic 계정의 크레딧이 부족합니다. Console에서 크레딧을 충전해주세요."),
    AI_IMAGE_INVALID(400, "SHOP_AI_009", "이미지를 읽을 수 없습니다. 3MB 이하의 JPG·PNG 캡처를 올려주세요."),

    CUSTOMER_NOT_FOUND(404, "SHOP_CUSTOMER_001", "고객을 찾을 수 없습니다."),
    CUSTOMER_MEMO_INVALID(400, "SHOP_CUSTOMER_002", "메모는 1,000자 이하로 입력해주세요."),
    CONVERSATION_NOT_FOUND(404, "SHOP_CONVERSATION_001", "상담 기록을 찾을 수 없습니다."),

    PLACE_QUERY_INVALID(400, "SHOP_PLACE_001", "찾을 장소 이름을 1~100자로 입력해주세요."),
    PLACE_RATE_LIMITED(429, "SHOP_PLACE_002", "요청이 너무 많습니다. 잠시 후 다시 시도해주세요."),

    PHONE_INVALID(400, "SHOP_PHONE_001", "휴대폰 번호를 확인해주세요."),
    PHONE_VERIFY_TOO_SOON(429, "SHOP_PHONE_002", "인증번호는 1분 뒤에 다시 받을 수 있습니다."),
    PHONE_VERIFY_DAILY_LIMIT(429, "SHOP_PHONE_003", "오늘은 이 번호로 인증번호를 더 받을 수 없습니다. 내일 다시 시도해주세요."),
    PHONE_VERIFY_RATE_LIMITED(429, "SHOP_PHONE_004", "요청이 너무 많습니다. 잠시 후 다시 시도해주세요."),
    PHONE_VERIFY_SEND_FAILED(502, "SHOP_PHONE_005", "인증번호를 보내지 못했습니다. 잠시 후 다시 시도해주세요."),
    PHONE_CODE_INVALID(400, "SHOP_PHONE_006", "인증번호가 맞지 않습니다."),
    PHONE_CODE_EXPIRED(400, "SHOP_PHONE_007", "인증 시간이 지났습니다. 인증번호를 다시 받아주세요."),
    PHONE_CODE_ATTEMPTS_EXCEEDED(400, "SHOP_PHONE_008", "인증번호를 여러 번 틀렸습니다. 인증번호를 다시 받아주세요."),
    PHONE_VERIFICATION_REQUIRED(400, "SHOP_PHONE_009", "휴대폰 인증을 다시 해주세요."),

    CUSTOMER_SIGNUP_INVALID(400, "SHOP_MEMBER_001", "가입 정보를 확인해주세요."),
    CUSTOMER_LOGIN_ID_TAKEN(409, "SHOP_MEMBER_002", "이미 사용 중인 아이디예요."),
    CUSTOMER_ALREADY_MEMBER(409, "SHOP_MEMBER_003", "이미 가입된 휴대폰 번호예요. 로그인해 주세요."),
    CUSTOMER_SIGNUP_CONFLICT(409, "SHOP_MEMBER_004", "이미 사용 중인 아이디이거나 가입된 번호예요. 다시 확인해 주세요."),
    CUSTOMER_LOGIN_FAILED(401, "SHOP_MEMBER_005", "아이디 또는 비밀번호가 맞지 않아요."),
    CUSTOMER_LOCKED(423, "SHOP_MEMBER_006", "비밀번호를 여러 번 틀려 10분 동안 로그인할 수 없어요."),
    CUSTOMER_RATE_LIMITED(429, "SHOP_MEMBER_007", "요청이 너무 많습니다. 잠시 후 다시 시도해주세요."),
    CUSTOMER_UNAUTHORIZED(401, "SHOP_MEMBER_008", "다시 로그인해 주세요."),
    KAKAO_LOGIN_UNAVAILABLE(503, "SHOP_MEMBER_009", "지금은 카카오 로그인을 쓸 수 없어요. 아이디로 로그인해 주세요."),
    KAKAO_LOGIN_FAILED(502, "SHOP_MEMBER_010", "카카오 로그인에 실패했어요. 다시 시도해 주세요."),
    KAKAO_PHONE_REQUIRED(400, "SHOP_MEMBER_011", "카카오 계정에 휴대폰 번호가 없어요. 일반 회원가입을 이용해 주세요."),
    KAKAO_ALREADY_LINKED(409, "SHOP_MEMBER_012", "이 휴대폰 번호는 다른 카카오 계정과 연결되어 있어요."),

    VENDOR_REGION_INVALID(400, "SHOP_VENDOR_001", "지역을 확인해주세요. (시도 20자, 시군구 30자 이내)"),

    SITE_SETTING_FORBIDDEN(403, "SHOP_SITE_001", "사이트 설정을 관리할 권한이 없습니다."),
    SITE_SETTING_KEY_UNKNOWN(404, "SHOP_SITE_002", "알 수 없는 설정 항목입니다."),
    SITE_SETTING_VALUE_INVALID(400, "SHOP_SITE_003", "설정 값은 500자 이하로, 줄바꿈 없이 입력해주세요."),
    SITE_SETTING_NOT_SET(400, "SHOP_SITE_004", "먼저 값을 저장해주세요."),
    SITE_SETTING_TEST_UNSUPPORTED(400, "SHOP_SITE_005", "연결 확인을 지원하지 않는 항목입니다.");

    private final int status;
    private final String code;
    private final String message;

    ShopErrorCode(int status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }

    @Override public int getStatus() { return status; }
    @Override public String getCode() { return code; }
    @Override public String getMessage() { return message; }
}
