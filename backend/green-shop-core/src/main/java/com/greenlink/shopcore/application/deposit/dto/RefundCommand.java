package com.greenlink.shopcore.application.deposit.dto;

import com.greenlink.shopcore.domain.deposit.model.DepositMethod;

import java.time.LocalDate;

/** 환불 기록(#1119) */
public record RefundCommand(LocalDate refundedOn, DepositMethod method, long amount, String reason) {}
