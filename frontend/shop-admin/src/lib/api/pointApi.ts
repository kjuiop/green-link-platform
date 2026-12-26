import type { OrderPoints, PointPlan, PointPreviewLine, ProductPointPolicy } from '@/types/point'
import { apiFetch } from './client'

/** 고객 기본 적립률(#1207). rate null = 미설정 */
export function fetchCustomerPointRate(brandId: number, customerId: number): Promise<{ rate: number | null }> {
  return apiFetch<{ rate: number | null }>(`/api/brands/${brandId}/customers/${customerId}/point-rate`)
}

export function updateCustomerPointRate(brandId: number, customerId: number, rate: number | null): Promise<{ rate: number | null }> {
  return apiFetch<{ rate: number | null }>(`/api/brands/${brandId}/customers/${customerId}/point-rate`, {
    method: 'PUT',
    body: { rate },
  })
}

/** 브랜드 기본 적립률(#1213) — 고객률 미설정 고객에 적용. rate null = 미설정(0%) */
export function fetchBrandPointRate(brandId: number): Promise<{ rate: number | null }> {
  return apiFetch<{ rate: number | null }>(`/api/brands/${brandId}/customers/point-default-rate`)
}

export function updateBrandPointRate(brandId: number, rate: number | null): Promise<{ rate: number | null }> {
  return apiFetch<{ rate: number | null }>(`/api/brands/${brandId}/customers/point-default-rate`, {
    method: 'PUT',
    body: { rate },
  })
}

export function updateProductPointPolicy(
  brandId: number,
  productId: number,
  policy: ProductPointPolicy,
  rate: number | null,
): Promise<{ productId: number; pointPolicy: ProductPointPolicy; pointRate: number | null }> {
  return apiFetch(`/api/brands/${brandId}/products/${productId}/point-policy`, {
    method: 'PUT',
    body: { policy, rate },
  })
}

export function fetchOrderPoints(brandId: number, orderId: number): Promise<OrderPoints> {
  return apiFetch<OrderPoints>(`/api/brands/${brandId}/orders/${orderId}/points`)
}

/** 신규주문·주문수정 예상 포인트(저장하지 않음) */
export function previewOrderPoints(
  brandId: number,
  body: { customerId: number | null; orderId?: number | null; adjustmentAmount: number; lines: PointPreviewLine[] },
): Promise<PointPlan> {
  return apiFetch<PointPlan>(`/api/brands/${brandId}/orders/points-preview`, { method: 'POST', body })
}
