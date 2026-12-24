/** 주문 누적 매출·원가(#1111). costMissing: 매출은 있는데 원가 기록 없음 — 원가 0원 확정이 아님 */
export interface LedgerTotals {
  sale: number
  cost: number
  profit: number
  costMissing: boolean
}

export interface LedgerRow {
  orderId: number
  orderNo: string
  createdAt: string
  deliveryAt: string
  ordererName: string
  orderStatus: string
  /** 이 달 기록 합(지난 달 주문의 이번 달 취소·수정 차액 포함) */
  monthSale: number
  monthCost: number
  /** 주문 누적 */
  total: LedgerTotals
}

export interface MonthlyLedger {
  /** YYYY-MM */
  month: string
  sale: number
  cost: number
  grossProfit: number
  costMissingCount: number
  /** 원가 미등록 주문이 없어 이익이 확정 값 */
  profitConfirmed: boolean
  orderCount: number
  rows: LedgerRow[]
  /** 입금일이 이 달인 정상 입금 합(#1113, 매출월과 따로) */
  depositTotal: number
}
