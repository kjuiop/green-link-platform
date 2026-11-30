import { authHeaders, fetchWithAuth } from './fetchWithAuth'

export type SettlementType = 'VENDOR' | 'ORDERING' | 'ALL' | 'BOTH'

export interface MySettlementResult {
  companyType: 'VENDOR' | 'ORDERING' | 'BOTH'
  vendorOrders: SettlementOrder[]
  orderingOrders: SettlementOrder[]
}

export interface SettlementSummary {
  companyId: number
  companyName: string
  companyType: string
  count: number
  orderAmountTotal: number
  orderingDiscountTotal: number
  orderingSettlementTotal: number
  vendorGrossTotal: number
  vendorFeeTotal: number
  vendorAmountTotal: number
  completed: boolean
  completedAt: string | null
}

export interface SettlementOrder {
  orderId: number
  orderNumber: string
  counterpartCompanyName: string
  productName: string
  placeName: string
  ordererName: string
  deliveredAt: string
  orderAmount: number
  extraCost: number | null
  adjustAmount: number | null
  vendorFee: number | null
  orderingFeeDiscountType: 'NONE' | 'PERCENT' | 'FIXED' | null
  orderingDiscountAmount: number | null
  orderingSettlementAmount: number | null
  settlementAmount: number
}

/** 발주금액 = 주문금액 + 추가비용 + 조정금액 */
export function totalAmountOf(o: Pick<SettlementOrder, 'orderAmount' | 'extraCost' | 'adjustAmount'>): number {
  return o.orderAmount + (o.extraCost ?? 0) + (o.adjustAmount ?? 0)
}

export async function fetchAdminSettlementDetail(
  companyId: number,
  fromDate: string,
  toDate: string,
  type: SettlementType
): Promise<SettlementOrder[]> {
  const params = new URLSearchParams({ fromDate, toDate, type })
  const res = await fetchWithAuth(`/api/admin/settlements/${companyId}?${params}`, { headers: authHeaders() })
  if (!res.ok) throw new Error('정산 상세 조회에 실패했습니다.')
  return res.json()
}

const SETTINGS_BASE = '/api/admin/settings/settlements'

export async function fetchSettingsSettlements(
  fromDate: string,
  toDate: string,
  type: SettlementType
): Promise<SettlementSummary[]> {
  const params = new URLSearchParams({ fromDate, toDate, type })
  const res = await fetchWithAuth(`${SETTINGS_BASE}?${params}`, { headers: authHeaders() })
  if (!res.ok) throw new Error('정산 목록 조회에 실패했습니다.')
  return res.json()
}

export async function fetchSettingsSettlementDetail(
  companyId: number,
  fromDate: string,
  toDate: string,
  type: SettlementType
): Promise<SettlementOrder[]> {
  const params = new URLSearchParams({ fromDate, toDate, type })
  const res = await fetchWithAuth(`${SETTINGS_BASE}/${companyId}?${params}`, { headers: authHeaders() })
  if (!res.ok) throw new Error('정산 상세 조회에 실패했습니다.')
  return res.json()
}

export async function completeSettingsSettlement(
  companyId: number,
  fromDate: string,
  toDate: string,
  type: SettlementType
): Promise<void> {
  const params = new URLSearchParams({ fromDate, toDate, type })
  const res = await fetchWithAuth(`${SETTINGS_BASE}/${companyId}/complete?${params}`, {
    method: 'POST',
    headers: authHeaders(),
  })
  if (!res.ok) throw new Error('정산완료 처리에 실패했습니다.')
}

export async function cancelSettingsSettlement(
  companyId: number,
  fromDate: string,
  toDate: string,
  type: SettlementType
): Promise<void> {
  const params = new URLSearchParams({ fromDate, toDate, type })
  const res = await fetchWithAuth(`${SETTINGS_BASE}/${companyId}/complete?${params}`, {
    method: 'DELETE',
    headers: authHeaders(),
  })
  if (!res.ok) throw new Error('정산완료 취소에 실패했습니다.')
}

export function getSettingsSettlementExcelUrl(
  companyId: number,
  fromDate: string,
  toDate: string,
  type: SettlementType
): string {
  const params = new URLSearchParams({ fromDate, toDate, type, companyId: String(companyId) })
  return `${SETTINGS_BASE}/excel?${params}`
}

export function getSettlementExcelUrl(
  companyId: number,
  fromDate: string,
  toDate: string,
  type: SettlementType
): string {
  const params = new URLSearchParams({ fromDate, toDate, type, companyId: String(companyId) })
  return `/api/admin/settlements/excel?${params}`
}

export async function fetchMySettlement(
  fromDate: string,
  toDate: string
): Promise<MySettlementResult> {
  const params = new URLSearchParams({ fromDate, toDate })
  const res = await fetchWithAuth(`/api/settlements/my?${params}`, { headers: authHeaders() })
  if (!res.ok) throw new Error('내 정산내역 조회에 실패했습니다.')
  return res.json()
}
