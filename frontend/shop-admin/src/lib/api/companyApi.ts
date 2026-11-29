import type { CompanyOverview } from '@/types/company'
import { apiFetch } from './client'

export function fetchCompanyOverviews(): Promise<CompanyOverview[]> {
  return apiFetch<CompanyOverview[]>('/api/admin/companies')
}
