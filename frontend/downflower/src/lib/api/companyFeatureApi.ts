import { authHeaders, fetchWithAuth } from './fetchWithAuth'

export interface CompanyFeature {
  code: string
  label: string
  enabled: boolean
  available: boolean
}

async function errorMessage(res: Response, fallback: string): Promise<string> {
  try {
    const body = await res.json()
    return body.message || fallback
  } catch {
    return fallback
  }
}

export async function fetchCompanyFeatures(companyId: number): Promise<CompanyFeature[]> {
  const res = await fetchWithAuth(`/api/admin/companies/${companyId}/features`, { headers: authHeaders() })
  if (!res.ok) throw new Error(await errorMessage(res, '기능 허용 정보를 불러오지 못했습니다.'))
  return res.json()
}

export async function updateCompanyFeature(companyId: number, code: string, enabled: boolean): Promise<CompanyFeature> {
  const res = await fetchWithAuth(`/api/admin/companies/${companyId}/features/${code}`, {
    method: 'PUT',
    headers: { ...authHeaders(), 'Content-Type': 'application/json' },
    body: JSON.stringify({ enabled }),
  })
  if (!res.ok) throw new Error(await errorMessage(res, '기능 허용 변경에 실패했습니다.'))
  return res.json()
}
