package com.greenlink.shopcore.application.print.dto;

import com.greenlink.shopcore.domain.print.model.PrintLog;

/** 만든 출력 기록과, 원본 반영 후의 주문 버전(화면이 다음 수정에 쓴다) */
public record PrintRequested(PrintLog print, Long orderVersion) {}
