import type { AdminOrderDetail, AdminOrderPage, OrderStatusFilter } from '@/types/order'
import { apiFetch } from './client'

const base = (brandId: number) => `/api/brands/${brandId}/orders`

export interface OrderQuery {
  status: OrderStatusFilter
  keyword: string
  page: number
  size: number
}

export function fetchOrders(brandId: number, q: OrderQuery): Promise<AdminOrderPage> {
  const params = new URLSearchParams({ page: String(q.page), size: String(q.size) })
  if (q.status !== 'ALL') params.set('status', q.status)
  if (q.keyword.trim()) params.set('keyword', q.keyword.trim())
  return apiFetch<AdminOrderPage>(`${base(brandId)}?${params}`)
}

export function fetchOrder(brandId: number, orderId: number): Promise<AdminOrderDetail> {
  return apiFetch<AdminOrderDetail>(`${base(brandId)}/${orderId}`)
}
