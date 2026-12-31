package com.greenlink.shopcore.application.customer.importing;

/**
 * 같은 번호를 합칠 때 바뀐(또는 지키고 남긴) 칸. rowNo 는 그 값을 가져온 엑셀 행(기존 고객과 비교면 null).
 * FILLED: 빈 칸을 채움, OVERWRITTEN: 파일 안에서 뒤 행 값으로 덮어씀, KEPT: 이미 등록된 값을 지키고 엑셀 값은 메모로.
 */
public record FieldChange(Integer rowNo, String field, String before, String after, Action action) {
    public enum Action { FILLED, OVERWRITTEN, KEPT }
}
