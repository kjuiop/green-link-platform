import type {
  AdminCustomerDetail,
  AdminCustomerPage,
  AdminPointSummary,
  CustomerContact,
  CustomerContactInput,
  CustomerExtras,
  CustomerImportChunkResult,
  CustomerImportPreview,
  CustomerDuplicates,
  CustomerProfileInput,
  CustomerSegmentFilter,
} from '@/types/customer'
import { apiFetch } from './client'

const base = (brandId: number) => `/api/brands/${brandId}/customers`

export interface CustomerQuery {
  segment: CustomerSegmentFilter
  keyword: string
  page: number
  size: number
}

export function fetchCustomers(brandId: number, q: CustomerQuery): Promise<AdminCustomerPage> {
  const params = new URLSearchParams({ page: String(q.page), size: String(q.size) })
  if (q.segment !== 'ALL') params.set('segment', q.segment)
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

/** 직원 고객 등록(#1095). 같은 전화번호가 있으면 409 SHOP_CUSTOMER_004 */
export function registerCustomer(brandId: number, body: CustomerProfileInput): Promise<AdminCustomerDetail> {
  return apiFetch<AdminCustomerDetail>(base(brandId), { method: 'POST', body })
}

/** 이름(비회원만)·거래처 정보 수정(#1095). 전화번호는 바꾸지 않는다 */
export function updateCustomerProfile(brandId: number, customerId: number, body: CustomerProfileInput): Promise<AdminCustomerDetail> {
  return apiFetch<AdminCustomerDetail>(`${base(brandId)}/${customerId}/profile`, { method: 'PUT', body })
}

/** 등록 전 중복 찾기(#1095) */
export function findCustomerDuplicates(brandId: number, phone: string, bizNo: string): Promise<CustomerDuplicates> {
  const params = new URLSearchParams()
  if (phone.trim()) params.set('phone', phone.trim())
  if (bizNo.trim()) params.set('bizNo', bizNo.trim())
  return apiFetch<CustomerDuplicates>(`${base(brandId)}/duplicates?${params}`)
}

/** 고객 연락처(#1142), 등록 순 */
export function fetchCustomerContacts(brandId: number, customerId: number): Promise<CustomerContact[]> {
  return apiFetch<CustomerContact[]>(`${base(brandId)}/${customerId}/contacts`)
}

export function addCustomerContact(brandId: number, customerId: number, body: CustomerContactInput): Promise<CustomerContact> {
  return apiFetch<CustomerContact>(`${base(brandId)}/${customerId}/contacts`, { method: 'POST', body })
}

export function updateCustomerContact(
  brandId: number,
  customerId: number,
  contactId: number,
  body: CustomerContactInput,
): Promise<CustomerContact> {
  return apiFetch<CustomerContact>(`${base(brandId)}/${customerId}/contacts/${contactId}`, { method: 'PUT', body })
}

export function deleteCustomerContact(brandId: number, customerId: number, contactId: number): Promise<void> {
  return apiFetch<void>(`${base(brandId)}/${customerId}/contacts/${contactId}`, { method: 'DELETE' })
}

/** 고객 추가 정보(#1220) */
export function fetchCustomerExtras(brandId: number, customerId: number): Promise<CustomerExtras> {
  return apiFetch<CustomerExtras>(`${base(brandId)}/${customerId}/extras`)
}

export function updateCustomerExtras(brandId: number, customerId: number, body: CustomerExtras): Promise<CustomerExtras> {
  return apiFetch<CustomerExtras>(`${base(brandId)}/${customerId}/extras`, { method: 'PUT', body })
}

/** 엑셀 가져오기 미리보기(#1220): 저장하지 않는다. 슈퍼·파트너 관리자만 */
export function previewCustomerImport(brandId: number, file: File): Promise<CustomerImportPreview> {
  const form = new FormData()
  form.append('file', file)
  return apiFetch<CustomerImportPreview>(`${base(brandId)}/import/preview`, { method: 'POST', body: form })
}

/** 미리보기 고객 목록의 [offset, offset+limit) 저장. 같은 묶음을 다시 보내도 두 번 들어가지 않는다 */
export function commitCustomerImport(
  brandId: number,
  token: string,
  segmentMap: Record<string, 'PERSONAL' | 'BUSINESS'>,
  offset: number,
  limit: number,
): Promise<CustomerImportChunkResult> {
  return apiFetch<CustomerImportChunkResult>(`${base(brandId)}/import/${encodeURIComponent(token)}/commit`, {
    method: 'POST',
    body: { segmentMap, offset, limit },
  })
}
