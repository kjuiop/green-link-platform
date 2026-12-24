package com.greenlink.shopcore.application.brand.dto;

/** 브랜드 사업체 정보 입력(#1121) */
public record BusinessInfoCommand(String businessName, String ownerName, String bizNo, String address, String phone,
                                  String bankName, String bankAccount, String accountHolder) {}
