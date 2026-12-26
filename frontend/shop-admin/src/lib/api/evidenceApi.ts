import { apiFetch } from './client'
import type { EvidenceType, OrderEvidence } from '@/types/evidence'

const base = (brandId: number, orderId: number) => `/api/brands/${brandId}/orders/${orderId}/evidence`

/** 주문 증빙처리(#1200) */
export function fetchOrderEvidence(brandId: number, orderId: number): Promise<OrderEvidence> {
  return apiFetch<OrderEvidence>(base(brandId, orderId))
}

export function markEvidenceIssued(brandId: number, orderId: number, type: EvidenceType, externalNo: string,
  memo: string): Promise<OrderEvidence> {
  return apiFetch<OrderEvidence>(`${base(brandId, orderId)}/issue`, { method: 'POST', body: { type, externalNo, memo } })
}

export function markEvidenceNotRequired(brandId: number, orderId: number, reason: string): Promise<OrderEvidence> {
  return apiFetch<OrderEvidence>(`${base(brandId, orderId)}/not-required`, { method: 'POST', body: { reason } })
}

export function revertEvidence(brandId: number, orderId: number, reason: string): Promise<OrderEvidence> {
  return apiFetch<OrderEvidence>(`${base(brandId, orderId)}/revert`, { method: 'POST', body: { reason } })
}
