package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.salesetting.dto.SyncResult;

public record SyncResultResponse(int created, int updated, int becameUnsellable, int restored, int reverseMargin) {

    public static SyncResultResponse from(SyncResult r) {
        return new SyncResultResponse(r.created(), r.updated(), r.becameUnsellable(), r.restored(), r.reverseMargin());
    }
}
