package com.greenlink.shopcore.application.customer.importing;

import com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment;

import java.util.List;

/**
 * 미리보기 결과(#1220). 저장은 아직 하지 않았다 — token 으로 확정한다.
 * 목록(errors·warnings·merges)은 앞에서부터 최대 {@link CustomerImportService#LIST_LIMIT}개, 건수는 전체.
 */
public record CustomerImportPreview(String token, int totalRows, int customers, int newCustomers,
                                    int existingCustomers, int mergedRows, int errorRows, int warningCount,
                                    long pointsTotal, List<SegmentValue> segmentValues, List<RowIssue> errors,
                                    List<RowIssue> warnings, List<MergeView> merges) {

    /** 파일에 나온 고객구분 값과 건수, 제안 매핑 */
    public record SegmentValue(String value, int count, ShopCustomerSegment suggested) {}

    public record RowIssue(int rowNo, String message) {}

    /** 합쳐지는 고객: 파일 안 같은 번호 여러 행 또는 이미 등록된 고객 */
    public record MergeView(String phone, String name, List<Integer> rows, Long existingCustomerId,
                            List<FieldChange> changes) {}
}
