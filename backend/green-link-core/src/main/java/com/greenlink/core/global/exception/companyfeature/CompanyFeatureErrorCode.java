package com.greenlink.core.global.exception.companyfeature;

import com.greenlink.core.global.exception.ErrorCode;

public enum CompanyFeatureErrorCode implements ErrorCode {

    COMPANY_NOT_FOUND(404, "CFEAT_001", "회사를 찾을 수 없습니다."),
    FEATURE_NOT_FOUND(404, "CFEAT_002", "알 수 없는 기능입니다."),
    FEATURE_TYPE_NOT_ALLOWED(400, "CFEAT_003", "이 회사 유형에서는 사용할 수 없는 기능입니다.");

    private final int status;
    private final String code;
    private final String message;

    CompanyFeatureErrorCode(int status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }

    @Override public int getStatus() { return status; }
    @Override public String getCode() { return code; }
    @Override public String getMessage() { return message; }
}
