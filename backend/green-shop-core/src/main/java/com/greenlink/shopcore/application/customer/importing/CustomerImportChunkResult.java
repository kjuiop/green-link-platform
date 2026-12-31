package com.greenlink.shopcore.application.customer.importing;

/** 확정 한 묶음 결과(#1220). nextOffset 이 total 이상이면 끝 */
public record CustomerImportChunkResult(int offset, int processed, int created, int merged, int unchanged,
                                        int pointsGranted, int nextOffset, int total) {}
