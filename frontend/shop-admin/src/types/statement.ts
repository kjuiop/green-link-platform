/** 월말 거래명세표(#1201) — 고객·월 단위로 여러 주문을 묶어 발행완료 처리한 기록 */
export interface StatementLine {
  orderId: number
  orderNo: string | null
  /** 발행 당시 매출 */
  saleAmount: number
  /** 지금 장부 매출 */
  currentSale: number
  cancelled: boolean
  changed: boolean
}

export interface MonthlyStatement {
  id: number
  statementNo: string
  month: string
  status: 'ISSUED' | 'VOIDED'
  orderCount: number
  totalAmount: number
  externalNo: string | null
  memo: string | null
  issuedAt: string
  issuedByName: string | null
  deliveredAt: string | null
  deliveredByName: string | null
  voidedAt: string | null
  voidedByName: string | null
  voidReason: string | null
  /** 발행 뒤 포함 주문이 취소됐거나 금액이 바뀜 */
  changed: boolean
  lines: StatementLine[]
}

export interface StatementList {
  statements: MonthlyStatement[]
  /** 주문 id → 든 명세표 번호(새 명세표에 넣을 수 없다) */
  lockedOrders: Record<string, string>
  canVoid: boolean
}
