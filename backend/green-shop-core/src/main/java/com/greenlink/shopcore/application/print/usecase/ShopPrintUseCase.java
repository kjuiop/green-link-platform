package com.greenlink.shopcore.application.print.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.print.dto.PrintRequestCommand;
import com.greenlink.shopcore.application.print.dto.PrintRequested;
import com.greenlink.shopcore.domain.print.model.PrintLog;

import java.util.List;

/** 주문 문서 출력 기록(#1125, 명세 8.3·T-027·T-034). 권한은 브랜드 접근 + 메뉴 API 경로(주문). */
public interface ShopPrintUseCase {

    PrintRequested request(ManagementActor actor, Long brandId, Long orderId, PrintRequestCommand command);

    /** printed=true 인쇄 확인, false 취소. 요청한 관리자·슈퍼관리자만, 요청 상태에서만. */
    PrintLog resolve(ManagementActor actor, Long brandId, Long orderId, Long printId, boolean printed);

    List<PrintLog> history(ManagementActor actor, Long brandId, Long orderId);
}
