import type { DashboardSummary } from '@/types/dashboard'
import { apiFetch } from './client'

export function fetchDashboardSummary(brandId: number): Promise<DashboardSummary> {
  return apiFetch<DashboardSummary>(`/api/brands/${brandId}/dashboard`)
}
