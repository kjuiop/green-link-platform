package com.greenlink.shopcore.application.customerauth.dto;

public record CustomerSession(String accessToken, CustomerMember member) {
}
