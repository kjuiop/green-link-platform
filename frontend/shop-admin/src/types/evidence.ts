/** 주문 증빙처리(#1200). 입금(미수)과 별개 */
export type EvidenceStatus = 'PENDING' | 'ISSUED' | 'NOT_REQUIRED'
export type EvidenceType = 'TAX_INVOICE' | 'CASH_RECEIPT' | 'TRANSACTION_STATEMENT' | 'SIMPLE_RECEIPT' | 'OTHER'

export const EVIDENCE_STATUS_LABEL: Record<EvidenceStatus, string> = {
  PENDING: '미처리',
  ISSUED: '발행완료',
  NOT_REQUIRED: '발행 불필요',
}

export const EVIDENCE_TYPE_LABEL: Record<EvidenceType, string> = {
  TAX_INVOICE: '세금계산서',
  CASH_RECEIPT: '현금영수증',
  TRANSACTION_STATEMENT: '거래명세표',
  SIMPLE_RECEIPT: '간이영수증',
  OTHER: '기타',
}

export interface EvidenceIssue {
  id: number
  type: EvidenceType
  source: 'MANUAL' | 'API'
  externalNo: string | null
  memo: string | null
  internalDocId: string | null
  issuedAt: string
  issuedByName: string | null
  revoked: boolean
  revokedAt: string | null
  revokedByName: string | null
  revokeReason: string | null
}

export interface OrderEvidence {
  status: EvidenceStatus
  changedByName: string | null
  changedAt: string | null
  reason: string | null
  issues: EvidenceIssue[]
  canRevert: boolean
  cancelled: boolean
  /** 든 월말 거래명세표(#1201) — 있으면 개별 되돌리기 대신 명세표 취소 */
  statementNo: string | null
}
