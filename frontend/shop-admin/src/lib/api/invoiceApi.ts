import type { BusinessInfo, BusinessInfoInput, Invoice } from '@/types/invoice'
import { apiDownload, apiFetch } from './client'

export function fetchBusinessInfo(brandId: number): Promise<BusinessInfo> {
  return apiFetch<BusinessInfo>(`/api/brands/${brandId}/business-info`)
}

export function saveBusinessInfo(brandId: number, body: BusinessInfoInput): Promise<BusinessInfo> {
  return apiFetch<BusinessInfo>(`/api/brands/${brandId}/business-info`, { method: 'PUT', body })
}

function invoicePath(brandId: number, customerId: number) {
  return `/api/brands/${brandId}/deposits/customers/${customerId}`
}

/** 그 달 청구 대상 주문 전부(선택은 화면에서) */
export function fetchInvoice(brandId: number, customerId: number, month: string): Promise<Invoice> {
  return apiFetch<Invoice>(`${invoicePath(brandId, customerId)}/invoice?month=${month}`)
}

/** 선택한 주문만 엑셀로 */
export function downloadInvoiceExcel(brandId: number, customerId: number, month: string, orderIds: number[]): Promise<void> {
  const q = new URLSearchParams({ month })
  if (orderIds.length > 0) q.set('orderIds', orderIds.join(','))
  return apiDownload(`${invoicePath(brandId, customerId)}/invoice.xlsx?${q}`, `청구서_${month}.xlsx`)
}
