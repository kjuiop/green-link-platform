/** 입금·배분·미수(#1113) */

export type DepositMethod = 'CASH' | 'TRANSFER' | 'CARD' | 'OTHER'
export type DepositStatus = 'ACTIVE' | 'CANCELLED'
export type ReceivableStatus = 'PG' | 'NONE' | 'UNPAID' | 'PARTIAL' | 'PAID' | 'OVERPAID'

export const DEPOSIT_METHOD_LABEL: Record<DepositMethod, string> = {
  CASH: '현금',
  TRANSFER: '계좌이체',
  CARD: '카드',
  OTHER: '기타',
}

export const RECEIVABLE_STATUS_LABEL: Record<ReceivableStatus, { label: string; className: string }> = {
  PG: { label: '결제 완료(PG)', className: 'bg-gray-100 text-gray-700' },
  NONE: { label: '입금 대상 아님', className: 'bg-gray-100 text-gray-500' },
  UNPAID: { label: '미입금', className: 'bg-red-50 text-red-700' },
  PARTIAL: { label: '부분 입금', className: 'bg-amber-50 text-amber-700' },
  PAID: { label: '입금 완료', className: 'bg-green-50 text-green-700' },
  OVERPAID: { label: '과입금', className: 'bg-purple-50 text-purple-700' },
}

export const DEPOSIT_AMOUNT_MAX = 100_000_000
export const DEPOSIT_CANCEL_REASON_MAX = 200

export interface DepositAllocation {
  id: number
  orderId: number
  orderNo: string | null
  amount: number
  createdAt: string
  releasedAt: string | null
  /** 입금 정상이고 해제 안 됨 */
  active: boolean
}

export interface Deposit {
  id: number
  customerId: number | null
  customerName: string | null
  /** YYYY-MM-DD */
  receivedOn: string
  method: DepositMethod
  amount: number
  allocatedAmount: number
  unallocatedAmount: number
  depositorName: string | null
  memo: string | null
  createdByName: string | null
  status: DepositStatus
  cancelReason: string | null
  cancelledAt: string | null
  createdAt: string
  allocations: DepositAllocation[]
}

export interface DepositList {
  items: Deposit[]
  totalCount: number
  /** 그 달 정상 입금 합 */
  totalAmount: number
}

export interface Receivable {
  orderId: number
  orderNo: string
  createdAt: string
  deliveryAt: string
  customerId: number | null
  ordererName: string
  orderStatus: string
  sale: number
  allocated: number
  outstanding: number
}

export interface ReceivableList {
  items: Receivable[]
  totalCount: number
  totalOutstanding: number
}

export interface OrderAllocationItem {
  allocationId: number
  depositId: number
  receivedOn: string
  method: DepositMethod
  depositorName: string | null
  amount: number
  createdAt: string
  active: boolean
}

export interface OrderDeposit {
  orderId: number
  sale: number
  allocated: number
  outstanding: number
  status: ReceivableStatus
  allocations: OrderAllocationItem[]
}

export interface StatementLine {
  at: string
  type: 'SALE' | 'DEPOSIT'
  refId: number
  /** SALE: 주문번호, DEPOSIT: 수단 */
  label: string
  /** SALE: 장부 사유, DEPOSIT: 입금자 */
  note: string | null
  amount: number
  balance: number
}

export interface CustomerStatement {
  customerId: number
  customerName: string | null
  saleTotal: number
  depositTotal: number
  /** 음수면 받을 돈보다 많이 받음(선수금) */
  balance: number
  lines: StatementLine[]
}

export interface AllocationInput {
  orderId: number
  amount: number
}

export interface DepositInput {
  customerId: number | null
  receivedOn: string
  method: DepositMethod
  amount: number
  depositorName: string
  memo: string
  allocations: AllocationInput[]
}
