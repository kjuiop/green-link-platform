import type { OrderDocument } from '@/types/document'
import { apiFetch } from './client'

const base = (brandId: number, orderId: number) => `/api/brands/${brandId}/orders/${orderId}/documents`

/** 거래명세표(#1129). 사업체 정보 없음·취소 주문은 409 */
export function fetchStatement(brandId: number, orderId: number): Promise<OrderDocument> {
  return apiFetch(`${base(brandId, orderId)}/statement`)
}

/** 간이영수증(#1129). 확인된 입금이 없으면 409 SHOP_DOC_002 */
export function fetchSimpleReceipt(brandId: number, orderId: number): Promise<OrderDocument> {
  return apiFetch(`${base(brandId, orderId)}/simple-receipt`)
}
