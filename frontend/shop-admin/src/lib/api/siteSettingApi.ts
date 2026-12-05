import type { SiteSetting, SiteSettingTestResult } from '@/types/siteSetting'
import { apiFetch } from './client'

const BASE = '/api/admin/site-settings'

export function fetchSiteSettings(): Promise<SiteSetting[]> {
  return apiFetch<SiteSetting[]>(BASE)
}

/** 빈 값이면 삭제. */
export function saveSiteSetting(key: string, value: string): Promise<SiteSetting> {
  return apiFetch<SiteSetting>(`${BASE}/${encodeURIComponent(key)}`, { method: 'PUT', body: { value: value.trim() } })
}

export function testSiteSetting(key: string): Promise<SiteSettingTestResult> {
  return apiFetch<SiteSettingTestResult>(`${BASE}/${encodeURIComponent(key)}/test`, { method: 'POST' })
}
