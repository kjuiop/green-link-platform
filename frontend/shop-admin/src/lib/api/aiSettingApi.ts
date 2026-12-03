import type { AiSetting, AiSettingInput } from '@/types/aiSetting'
import { apiFetch } from './client'

const base = (companyId: number) => `/api/companies/${companyId}/ai-settings`

export function fetchAiSetting(companyId: number): Promise<AiSetting> {
  return apiFetch<AiSetting>(base(companyId))
}

export function saveAiSetting(companyId: number, input: AiSettingInput): Promise<AiSetting> {
  return apiFetch<AiSetting>(base(companyId), {
    method: 'PUT',
    body: { apiKey: input.apiKey.trim() || null, model: input.model.trim() || null, enabled: input.enabled },
  })
}

export function verifyAiSetting(companyId: number): Promise<AiSetting> {
  return apiFetch<AiSetting>(`${base(companyId)}/verify`, { method: 'POST' })
}

export function deleteAiSetting(companyId: number): Promise<void> {
  return apiFetch<void>(base(companyId), { method: 'DELETE' })
}
