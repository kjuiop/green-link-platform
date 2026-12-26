package com.greenlink.shopcore.application.evidence.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.evidence.model.EvidenceIssue;
import com.greenlink.shopcore.domain.evidence.model.EvidenceStatus;
import com.greenlink.shopcore.domain.evidence.model.EvidenceType;
import com.greenlink.shopcore.domain.evidence.model.OrderEvidence;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 주문 증빙처리(#1200). 권한은 브랜드 접근 + 메뉴 API 경로(주문 관리), 되돌리기만 대표·슈퍼관리자.
 * 인쇄·출력 버튼은 증빙 상태를 바꾸지 않는다 — 여기 명시 처리로만 바뀐다.
 */
public interface ShopOrderEvidenceUseCase {

    EvidenceView get(ManagementActor actor, Long brandId, Long orderId);

    /** 발행완료(수동 기록): 종류 필수, 발행번호·메모 선택 */
    EvidenceView markIssued(ManagementActor actor, Long brandId, Long orderId, EvidenceType type, String externalNo,
                            String memo);

    /** 발행 불필요(발행 기록 아님), 사유 선택 */
    EvidenceView markNotRequired(ManagementActor actor, Long brandId, Long orderId, String reason);

    /** 미처리로 되돌리기 — 대표·슈퍼관리자, 사유 필수. 발행 기록은 남기고 되돌림 표시 */
    EvidenceView revert(ManagementActor actor, Long brandId, Long orderId, String reason);

    /** 목록 '증빙' 컬럼용(행이 없으면 미처리) */
    Map<Long, EvidenceStatus> statuses(Long brandId, Collection<Long> orderIds);

    /** canRevert: 이 사용자가 되돌리기를 할 수 있나(화면 버튼용), cancelled: 취소 주문 — 처리 버튼 숨김 */
    /** statementNo: 유효한 월말 거래명세표(#1201)에 든 주문이면 그 번호 — 개별 되돌리기 대신 명세표 취소 */
    record EvidenceView(OrderEvidence evidence, List<EvidenceIssue> issues, boolean canRevert, boolean cancelled,
                        String statementNo) {

        /** 유효한 명세표 발행 기록의 번호(명세표를 취소하면 기록이 되돌림 표시되므로 기록만 보면 된다) */
        public static String activeStatementNo(List<EvidenceIssue> issues) {
            return issues.stream().filter(EvidenceIssue::isActive)
                .filter(i -> i.getType() == com.greenlink.shopcore.domain.evidence.model.EvidenceType.TRANSACTION_STATEMENT)
                .map(EvidenceIssue::getInternalDocId)
                .filter(java.util.Objects::nonNull).findFirst().orElse(null);
        }
    }
}
