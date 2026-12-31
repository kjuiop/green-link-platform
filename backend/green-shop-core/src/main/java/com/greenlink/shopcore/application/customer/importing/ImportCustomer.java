package com.greenlink.shopcore.application.customer.importing;

import java.util.List;
import java.util.Map;

/**
 * 같은 번호 행을 하나로 합친 고객 한 명(#1220).
 * values: 합친 칸 값(예전 고객번호는 서로 다른 값을 ", " 로 이어 붙임), notes: 비고(서로 다른 값),
 * changes: 파일 안에서 채우거나 덮어쓴 칸, otherValues: 덮어써서 사라진 값("거래처명: A") — 메모로 남긴다.
 */
public record ImportCustomer(String phone, List<Integer> rows, Map<ImportField, String> values, List<String> senders,
                             long points, Integer orderCount, List<String> notes, List<FieldChange> changes,
                             List<String> otherValues, List<String> warnings) {

    public String rawSegment() {
        return values.get(ImportField.SEGMENT);
    }

    /** 테스트·합치기 보조: 포인트만 바꾼 사본 */
    public ImportCustomer withPoints(long newPoints) {
        return new ImportCustomer(phone, rows, values, senders, newPoints, orderCount, notes, changes, otherValues,
            warnings);
    }

    public int firstRow() {
        return rows.getFirst();
    }
}
