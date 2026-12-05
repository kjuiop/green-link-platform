package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.Size;

/** 길이는 도메인에서 앞뒤 공백을 정리한 뒤 1,000자로 본다. 여기선 지나치게 큰 요청만 막는다. */
public record UpdateCustomerMemoRequest(@Size(max = 2000) String memo) {}
