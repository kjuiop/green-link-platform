/** 주문 문서 출력 기록(#1125, 명세 8.3). 거래명세표·간이영수증(#1129)은 문구·원본 반영 없음 */
export type PrintDocType = 'DELIVERY_RECEIPT' | 'TRANSACTION_STATEMENT' | 'SIMPLE_RECEIPT'
export type PrintStatus = 'REQUESTED' | 'PRINTED' | 'CANCELLED'

export const PRINT_DOC_LABEL: Record<PrintDocType, string> = {
  DELIVERY_RECEIPT: '인수증',
  TRANSACTION_STATEMENT: '거래명세표',
  SIMPLE_RECEIPT: '간이영수증',
}

/** 요청 = 인쇄됐는지 아직 확인 안 됨(T-034) */
export const PRINT_STATUS_META: Record<PrintStatus, { label: string; className: string }> = {
  REQUESTED: { label: '확인 필요', className: 'bg-amber-100 text-amber-800' },
  PRINTED: { label: '인쇄됨', className: 'bg-green-100 text-green-700' },
  CANCELLED: { label: '취소', className: 'bg-gray-100 text-gray-600' },
}

export interface PrintLog {
  id: number
  orderId: number
  docType: PrintDocType
  templateVersion: string
  requestedByAdminId: number | null
  requestedByName: string | null
  requestedAt: string
  status: PrintStatus
  resolvedAt: string | null
  reprintReason: string | null
  showAmount: boolean
  ribbonLeft: string | null
  ribbonRight: string | null
  cardMessage: string | null
  appliedToOrder: boolean
  /** 요청 상태이고 내가 요청자(또는 슈퍼관리자) */
  canResolve: boolean
}

/** 문구를 보내지 않으면(undefined) 주문 문구로 출력. applyToOrder 면 원본 주문에도 저장(T-027) */
export interface PrintRequestBody {
  docType: PrintDocType
  showAmount: boolean
  ribbonLeft?: string
  ribbonRight?: string
  cardMessage?: string
  applyToOrder: boolean
  expectedVersion?: number
  reprintReason?: string
}
