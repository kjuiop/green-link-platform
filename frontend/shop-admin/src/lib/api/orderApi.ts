import type { AdminOrderDetail, AdminOrderPage, OrderProgressFilter, OrderStatusFilter } from '@/types/order'
import { apiFetch } from './client'

const base = (brandId: number) => `/api/brands/${brandId}/orders`

export interface OrderQuery {
  status: OrderStatusFilter
  progress: OrderProgressFilter
  keyword: string
  page: number
  size: number
}

export function fetchOrders(brandId: number, q: OrderQuery): Promise<AdminOrderPage> {
  const params = new URLSearchParams({ page: String(q.page), size: String(q.size) })
  if (q.status !== 'ALL') params.set('status', q.status)
  if (q.progress !== 'ALL') params.set('progress', q.progress)
  if (q.keyword.trim()) params.set('keyword', q.keyword.trim())
  return apiFetch<AdminOrderPage>(`${base(brandId)}?${params}`)
}

/** 결제 완료로 처리(테스트) → 바로 온우림 발주. 슈퍼관리자 + 개발 서버만 */
export function markTestPayment(brandId: number, orderId: number): Promise<AdminOrderDetail> {
  return apiFetch<AdminOrderDetail>(`${base(brandId)}/${orderId}/test-payment`, { method: 'POST' })
}

/** 발주 실패 → 온우림 발주 다시 시도. 슈퍼관리자만 */
export function retryOnurimOrder(brandId: number, orderId: number): Promise<AdminOrderDetail> {
  return apiFetch<AdminOrderDetail>(`${base(brandId)}/${orderId}/retry-onurim`, { method: 'POST' })
}

export function fetchOrder(brandId: number, orderId: number): Promise<AdminOrderDetail> {
  return apiFetch<AdminOrderDetail>(`${base(brandId)}/${orderId}`)
}
