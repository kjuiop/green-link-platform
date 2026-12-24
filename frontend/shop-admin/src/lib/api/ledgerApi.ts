import type { LedgerTotals, MonthlyLedger } from '@/types/ledger'
import { apiFetch } from './client'

const base = (brandId: number) => `/api/brands/${brandId}/ledger`

export function fetchMonthlyLedger(brandId: number, month: string, page: number, size: number): Promise<MonthlyLedger> {
  const q = new URLSearchParams({ month, page: String(page), size: String(size) })
  return apiFetch<MonthlyLedger>(`${base(brandId)}/monthly?${q}`)
}

export function fetchOrderLedger(brandId: number, orderId: number): Promise<LedgerTotals> {
  return apiFetch<LedgerTotals>(`${base(brandId)}/orders/${orderId}`)
}
