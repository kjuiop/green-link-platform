import type { AdminOrderRow } from './order'

export type CustomerType = 'GUEST' | 'MEMBER'
export type CustomerTypeFilter = 'ALL' | CustomerType

export const CUSTOMER_TYPE_OPTIONS: { value: CustomerTypeFilter; label: string }[] = [
  { value: 'ALL', label: '전체 고객' },
  { value: 'GUEST', label: '비회원' },
  { value: 'MEMBER', label: '회원' },
]

export const CUSTOMER_TYPE_LABEL: Record<string, { label: string; className: string }> = {
  GUEST: { label: '비회원', className: 'bg-gray-100 text-gray-700' },
  MEMBER: { label: '회원', className: 'bg-emerald-100 text-emerald-700' },
}

/** 메모 최대 길이(서버와 같음) */
export const CUSTOMER_MEMO_MAX = 1000

export interface AdminCustomerRow {
  id: number
  type: string
  name: string
  /** 숫자만 */
  phone: string
  /** 결제 완료 이후 주문 수·금액 */
  orderCount: number
  paidAmount: number
  lastOrderAt: string | null
  createdAt: string
  /** 메모 첫 줄(없으면 null) */
  memoPreview: string | null
}

export interface AdminCustomerPage {
  items: AdminCustomerRow[]
  total: number
  page: number
  size: number
}

export interface AdminCustomerDetail {
  id: number
  type: string
  name: string
  phone: string
  orderCount: number
  paidAmount: number
  lastOrderAt: string | null
  createdAt: string
  memo: string | null
  memoUpdatedByName: string | null
  memoUpdatedAt: string | null
  /** 최근 주문 20건(결제 전·만료 포함) */
  orders: AdminOrderRow[]
}
