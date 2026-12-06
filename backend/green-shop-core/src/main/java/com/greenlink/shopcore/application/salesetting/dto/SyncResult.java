package com.greenlink.shopcore.application.salesetting.dto;

public record SyncResult(int created, int updated, int becameUnsellable, int restored, int reverseMargin) {

    public static SyncResult empty() {
        return new SyncResult(0, 0, 0, 0, 0);
    }
}
