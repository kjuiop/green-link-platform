import type { PrintLog, PrintRequestBody } from '@/types/print'
import { apiFetch } from './client'

function base(brandId: number, orderId: number) {
  return `/api/brands/${brandId}/orders/${orderId}/prints`
}

/** 출력 요청 기록(인쇄 창 열기 전). orderVersion = 원본 반영 후 주문 버전 */
export function requestPrint(brandId: number, orderId: number, body: PrintRequestBody): Promise<{ print: PrintLog; orderVersion: number }> {
  return apiFetch(base(brandId, orderId), { method: 'POST', body })
}

/** 인쇄 결과: printed=true 인쇄됨, false 안 됨(취소) */
export function resolvePrint(brandId: number, orderId: number, printId: number, printed: boolean): Promise<PrintLog> {
  return apiFetch(`${base(brandId, orderId)}/${printId}`, { method: 'PATCH', body: { printed } })
}

export function fetchPrintHistory(brandId: number, orderId: number): Promise<PrintLog[]> {
  return apiFetch(base(brandId, orderId))
}
