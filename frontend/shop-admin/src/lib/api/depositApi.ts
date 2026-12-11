import type {
  AllocationInput,
  CustomerStatement,
  Deposit,
  DepositInput,
  DepositList,
  OrderDeposit,
  PrepaidList,
  ReceivableList,
  RefundInput,
} from '@/types/deposit'
import { apiFetch } from './client'

const base = (brandId: number) => `/api/brands/${brandId}/deposits`

export function fetchDeposits(brandId: number, month: string, page: number, size: number): Promise<DepositList> {
  const q = new URLSearchParams({ month, page: String(page), size: String(size) })
  return apiFetch<DepositList>(`${base(brandId)}?${q}`)
}

export function fetchDeposit(brandId: number, depositId: number): Promise<Deposit> {
  return apiFetch<Deposit>(`${base(brandId)}/${depositId}`)
}

export function registerDeposit(brandId: number, body: DepositInput): Promise<Deposit> {
  return apiFetch<Deposit>(base(brandId), { method: 'POST', body })
}

export function allocateDeposit(brandId: number, depositId: number, allocations: AllocationInput[]): Promise<Deposit> {
  return apiFetch<Deposit>(`${base(brandId)}/${depositId}/allocations`, {
    method: 'POST',
    body: { allocations },
  })
}

export function releaseAllocation(brandId: number, depositId: number, allocationId: number): Promise<Deposit> {
  return apiFetch<Deposit>(`${base(brandId)}/${depositId}/allocations/${allocationId}/release`, { method: 'POST' })
}

export function cancelDeposit(brandId: number, depositId: number, reason: string): Promise<Deposit> {
  return apiFetch<Deposit>(`${base(brandId)}/${depositId}/cancel`, { method: 'POST', body: { reason } })
}

export function fetchReceivables(brandId: number, customerId: number | null, page: number, size: number): Promise<ReceivableList> {
  const q = new URLSearchParams({ page: String(page), size: String(size) })
  if (customerId !== null) q.set('customerId', String(customerId))
  return apiFetch<ReceivableList>(`${base(brandId)}/receivables?${q}`)
}

export function fetchOrderDeposit(brandId: number, orderId: number): Promise<OrderDeposit> {
  return apiFetch<OrderDeposit>(`${base(brandId)}/orders/${orderId}`)
}

export function fetchCustomerStatement(brandId: number, customerId: number): Promise<CustomerStatement> {
  return apiFetch<CustomerStatement>(`${base(brandId)}/customers/${customerId}/statement`)
}

export function refundDeposit(brandId: number, depositId: number, body: RefundInput): Promise<Deposit> {
  return apiFetch<Deposit>(`${base(brandId)}/${depositId}/refunds`, { method: 'POST', body })
}

export function cancelRefund(brandId: number, depositId: number, refundId: number, reason: string): Promise<Deposit> {
  return apiFetch<Deposit>(`${base(brandId)}/${depositId}/refunds/${refundId}/cancel`, { method: 'POST', body: { reason } })
}

export function assignDepositCustomer(brandId: number, depositId: number, customerId: number): Promise<Deposit> {
  return apiFetch<Deposit>(`${base(brandId)}/${depositId}/customer`, { method: 'POST', body: { customerId } })
}

export function fetchPrepaid(brandId: number, page: number, size: number): Promise<PrepaidList> {
  const q = new URLSearchParams({ page: String(page), size: String(size) })
  return apiFetch<PrepaidList>(`${base(brandId)}/prepaid?${q}`)
}

/** 주문 고객의 선수금으로 미수를 채운다(금액 없으면 min(미수, 선수금)). 바뀐 주문 입금 상태를 돌려준다 */
export function applyPrepaidToOrder(brandId: number, orderId: number): Promise<OrderDeposit> {
  return apiFetch<OrderDeposit>(`${base(brandId)}/orders/${orderId}/use-prepaid`, { method: 'POST', body: {} })
}
