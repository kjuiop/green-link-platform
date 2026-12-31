package com.greenlink.shopcore.application.customer.importing;

import com.greenlink.shopcore.domain.customer.model.CustomerExtras;

/**
 * 엑셀 가져오기(#1220)에서 읽는 칸. 여기에 없는 칸(신용카드·DC카드·계좌번호 등)은 읽지도 저장하지도 않는다.
 * 보내는 분1~10은 목록이라 따로 다룬다.
 */
public enum ImportField {
    LEGACY_NO("예전 고객번호", Kind.TEXT, CustomerExtras.LEGACY_NO_MAX),
    SEGMENT("고객구분", Kind.TEXT, 30),
    GROUP_CODE("그룹코드", Kind.TEXT, CustomerExtras.CODE_MAX),
    COMPANY_NAME("거래처명", Kind.TEXT, 100),
    CEO_NAME("대표자명", Kind.TEXT, CustomerExtras.NAME_MAX),
    DEPARTMENT("부서", Kind.TEXT, CustomerExtras.NAME_MAX),
    JOB_TITLE("직급", Kind.TEXT, CustomerExtras.NAME_MAX),
    TEL("전화번호", Kind.PHONE, CustomerExtras.TEL_MAX),
    MOBILE("핸드폰", Kind.PHONE, CustomerExtras.TEL_MAX),
    WORK_POSTAL("직장 우편번호", Kind.POSTAL, 5),
    WORK_ADDRESS("직장주소", Kind.TEXT, CustomerExtras.ADDRESS_MAX),
    HOME_POSTAL("홈 우편번호", Kind.POSTAL, 5),
    HOME_ADDRESS("홈주소", Kind.TEXT, CustomerExtras.ADDRESS_MAX),
    ORDERER("발주자", Kind.TEXT, CustomerExtras.NAME_MAX),
    EMAIL("이메일", Kind.EMAIL, 100),
    BIRTH_DATE("생년월일", Kind.DATE, 10),
    ANNIVERSARY("결혼기념일", Kind.DATE, 10),
    BIZ_NO("사업자번호", Kind.BIZ_NO, 10),
    BIZ_NAME("사업처명", Kind.TEXT, CustomerExtras.BIZ_NAME_MAX),
    BIZ_POSTAL("사업자 우편번호", Kind.POSTAL, 5),
    BIZ_ADDRESS("사업자주소", Kind.TEXT, 200),
    BIZ_TYPE("업태", Kind.TEXT, 50),
    BIZ_ITEM("종목", Kind.TEXT, 50),
    REGISTERED_ON("고객등록일자", Kind.DATE, 10),
    POINTS("적립포인트", Kind.NUMBER, 12),
    ORDER_COUNT("거래건수", Kind.NUMBER, 7),
    NOTE("비고", Kind.TEXT, 1000);

    public enum Kind { TEXT, PHONE, POSTAL, EMAIL, DATE, BIZ_NO, NUMBER }

    private final String label;
    private final Kind kind;
    private final int max;

    ImportField(String label, Kind kind, int max) {
        this.label = label;
        this.kind = kind;
        this.max = max;
    }

    public String label() { return label; }
    public Kind kind() { return kind; }
    public int max() { return max; }

    /** 고객 정보에 그대로 저장되는 칸(고객구분·핸드폰·포인트·비고는 따로 처리) */
    public boolean stored() {
        return this != SEGMENT && this != MOBILE && this != POINTS && this != NOTE;
    }
}
