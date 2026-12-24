import type { AdminOrderRow } from '@/types/order'

/** 운영자 대시보드(한 브랜드). attention = orderFailed + rejectedOrCancelled + delayed */
export interface DashboardSummary {
  todayOrders: number
  /** 오늘 매출 — 장부 기준(오늘 기록된 매출 순액, #1111) */
  todayPaidAmount: number
  attention: number
  orderFailed: number
  rejectedOrCancelled: number
  delayed: number
  paymentPending: number
  waiting: number
  preparing: number
  exposedProducts: number
  reverseMarginProducts: number
  recentOrders: AdminOrderRow[]
  /** 처리할 주문(#1089) — 주문 관리 카드와 같은 숫자 */
  todayDelivery: number
  unchecked: number
  notDispatched: number
}
