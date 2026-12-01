import type {
  BulkMarginPreview,
  BulkMarginRequest,
  SaleSetting,
  SaleSettingPage,
  SaleStatus,
  SyncResult,
  VendorOption,
} from '@/types/onurimProduct'
import { apiFetch } from './client'

const base = (brandId: number) => `/api/brands/${brandId}/onurim-products`

export interface SaleSettingQuery {
  vendorCompanyId?: number
  status: SaleStatus
  keyword: string
  page: number
  size: number
}

export function fetchSaleSettings(brandId: number, q: SaleSettingQuery): Promise<SaleSettingPage> {
  const params = new URLSearchParams({ status: q.status, page: String(q.page), size: String(q.size) })
  if (q.vendorCompanyId !== undefined) params.set('vendorCompanyId', String(q.vendorCompanyId))
  if (q.keyword.trim()) params.set('keyword', q.keyword.trim())
  return apiFetch<SaleSettingPage>(`${base(brandId)}?${params}`)
}

export function fetchSaleVendors(brandId: number): Promise<VendorOption[]> {
  return apiFetch<VendorOption[]>(`${base(brandId)}/vendors`)
}

export function updateSaleSetting(
  brandId: number,
  id: number,
  salePrice: number | null,
  displayYn: boolean,
): Promise<SaleSetting> {
  return apiFetch<SaleSetting>(`${base(brandId)}/${id}`, { method: 'PATCH', body: { salePrice, displayYn } })
}

export function refreshSaleSettings(brandId: number): Promise<SyncResult> {
  return apiFetch<SyncResult>(`${base(brandId)}/refresh`, { method: 'POST' })
}

export function previewBulkMargin(brandId: number, req: BulkMarginRequest): Promise<BulkMarginPreview> {
  return apiFetch<BulkMarginPreview>(`${base(brandId)}/bulk-margin/preview`, { method: 'POST', body: req })
}

export function applyBulkMargin(brandId: number, req: BulkMarginRequest): Promise<{ updatedCount: number }> {
  return apiFetch<{ updatedCount: number }>(`${base(brandId)}/bulk-margin/apply`, { method: 'POST', body: req })
}
