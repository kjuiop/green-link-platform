import type {
  AllocationInput,
  CustomerStatement,
  Deposit,
  DepositInput,
  DepositList,
  OrderDeposit,
  ReceivableList,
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
  return apiFetch<Deposit>(base(brandId), { method: 'POST', body: JSON.stringify(body) })
}

export function allocateDeposit(brandId: number, depositId: number, allocations: AllocationInput[]): Promise<Deposit> {
  return apiFetch<Deposit>(`${base(brandId)}/${depositId}/allocations`, {
    method: 'POST',
    body: JSON.stringify({ allocations }),
  })
}

export function releaseAllocation(brandId: number, depositId: number, allocationId: number): Promise<Deposit> {
  return apiFetch<Deposit>(`${base(brandId)}/${depositId}/allocations/${allocationId}/release`, { method: 'POST' })
}

export function cancelDeposit(brandId: number, depositId: number, reason: string): Promise<Deposit> {
  return apiFetch<Deposit>(`${base(brandId)}/${depositId}/cancel`, { method: 'POST', body: JSON.stringify({ reason }) })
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
