import type { AdminCustomerDetail, AdminCustomerPage, AdminPointSummary, CustomerTypeFilter } from '@/types/customer'
import { apiFetch } from './client'

const base = (brandId: number) => `/api/brands/${brandId}/customers`

export interface CustomerQuery {
  type: CustomerTypeFilter
  keyword: string
  page: number
  size: number
}

export function fetchCustomers(brandId: number, q: CustomerQuery): Promise<AdminCustomerPage> {
  const params = new URLSearchParams({ page: String(q.page), size: String(q.size) })
  if (q.type !== 'ALL') params.set('type', q.type)
  if (q.keyword.trim()) params.set('keyword', q.keyword.trim())
  return apiFetch<AdminCustomerPage>(`${base(brandId)}?${params}`)
}

export function fetchCustomer(brandId: number, customerId: number): Promise<AdminCustomerDetail> {
  return apiFetch<AdminCustomerDetail>(`${base(brandId)}/${customerId}`)
}

/** 메모 저장. 비우면 지운다 */
export function saveCustomerMemo(brandId: number, customerId: number, memo: string): Promise<AdminCustomerDetail> {
  return apiFetch<AdminCustomerDetail>(`${base(brandId)}/${customerId}/memo`, { method: 'PUT', body: { memo } })
}

export function fetchCustomerPoints(brandId: number, customerId: number): Promise<AdminPointSummary> {
  return apiFetch<AdminPointSummary>(`${base(brandId)}/${customerId}/points`)
}

/** 관리자 지급(+)·차감(−). 회원만, 사유 필수 */
export function adjustCustomerPoints(brandId: number, customerId: number, amount: number, reason: string): Promise<AdminPointSummary> {
  return apiFetch<AdminPointSummary>(`${base(brandId)}/${customerId}/points/adjust`, {
    method: 'POST',
    body: { amount, reason },
  })
}
