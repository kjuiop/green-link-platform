import type { AuditLogPage } from '@/types/audit'
import { apiFetch } from './client'

export interface AuditLogQuery {
  companyId: number | null
  from: string
  to: string
  action: string
  page: number
  size: number
}

/** 슈퍼=전체(회사 선택), 파트너=자기 회사만(서버가 강제) */
export function fetchAuditLogs(q: AuditLogQuery): Promise<AuditLogPage> {
  const params = new URLSearchParams({ page: String(q.page), size: String(q.size) })
  if (q.companyId) params.set('companyId', String(q.companyId))
  if (q.from) params.set('from', q.from)
  if (q.to) params.set('to', q.to)
  if (q.action) params.set('action', q.action)
  return apiFetch<AuditLogPage>(`/api/audit-logs?${params}`)
}
