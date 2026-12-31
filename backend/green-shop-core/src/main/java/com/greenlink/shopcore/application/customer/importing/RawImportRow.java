package com.greenlink.shopcore.application.customer.importing;

import java.util.List;
import java.util.Map;

/** 엑셀 한 행(읽은 그대로의 글자). rowNo 는 엑셀 행 번호(1부터) */
public record RawImportRow(int rowNo, Map<ImportField, String> values, List<String> senders) {
    public RawImportRow {
        values = Map.copyOf(values);
        senders = senders == null ? List.of() : List.copyOf(senders);
    }
}
