package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotNull;

/** printed=true 인쇄 확인, false 인쇄 안 됨(취소) */
public record PrintResolveRequest(@NotNull Boolean printed) {}
