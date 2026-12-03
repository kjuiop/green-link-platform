package com.greenlink.shopcore.application.ai.dto;

public enum EventKind {
    FUNERAL, WEDDING, OTHER;

    public static EventKind parse(String value) {
        if (value == null) {
            return OTHER;
        }
        try {
            return valueOf(value.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return OTHER;
        }
    }
}
