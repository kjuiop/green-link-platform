export type SaleStatus = 'ALL' | 'SELLABLE' | 'UNSELLABLE' | 'NO_SALE_PRICE' | 'REVERSE_MARGIN' | 'DISPLAYED'

export interface SaleSetting {
  id: number
  onurimProductId: number
  vendorCompanyId: number
  vendorName: string | null
  name: string
  category: string | null
  onurimPrice: number
  salePrice: number | null
  displayYn: boolean
  sellable: boolean
  onurimEnabled: boolean
  onurimDeleted: boolean
  vendorAvailable: boolean
  reverseMargin: boolean
  noSalePrice: boolean
  lastSyncedAt: string | null
}

export interface SaleSettingPage {
  items: SaleSetting[]
  total: number
  page: number
  size: number
}

export interface VendorOption {
  companyId: number
  name: string | null
}

export interface SyncResult {
  created: number
  updated: number
  becameUnsellable: number
  restored: number
  reverseMargin: number
}

export type BulkMode = 'PERCENT' | 'FIXED'

export interface BulkMarginRequest {
  vendorCompanyId?: number
  saleSettingIds?: number[]
  mode: BulkMode
  value: number
  overwriteExisting: boolean
}

export interface BulkMarginPreviewItem {
  id: number
  name: string
  onurimPrice: number
  currentSalePrice: number | null
  newSalePrice: number
}

export interface BulkMarginPreview {
  items: BulkMarginPreviewItem[]
  targetCount: number
  skippedCount: number
}
