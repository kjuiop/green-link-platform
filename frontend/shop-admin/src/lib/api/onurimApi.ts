import type {
  OnurimApplication, OnurimApplicationDetail, OnurimApplicationPage, OnurimApplicationStatus, OnurimApplyDocuments,
  OnurimApplyForm, OnurimCompanyType, OnurimDocumentRequirement,
} from '@/types/onurim'
import { apiFetch } from './client'

export function fetchOnurimApplication(): Promise<OnurimApplication | undefined> {
  return apiFetch<OnurimApplication | undefined>('/api/onurim-application')
}

export function fetchOnurimDocumentRequirement(): Promise<OnurimDocumentRequirement> {
  return apiFetch<OnurimDocumentRequirement>('/api/onurim-application/documents')
}

export function applyOnurim(form: OnurimApplyForm, docs: OnurimApplyDocuments): Promise<OnurimApplication> {
  const body = new FormData()
  body.append('data', new Blob([JSON.stringify(form)], { type: 'application/json' }))
  if (docs.businessDoc) body.append('businessDoc', docs.businessDoc, docs.businessDoc.name)
  if (docs.bankDoc) body.append('bankDoc', docs.bankDoc, docs.bankDoc.name)
  return apiFetch<OnurimApplication>('/api/onurim-application', { method: 'POST', body })
}

// #1157 슈퍼관리자 심사
export function fetchOnurimApplicationsForReview(status: OnurimApplicationStatus, page: number, size: number): Promise<OnurimApplicationPage> {
  const params = new URLSearchParams({ status, page: String(page), size: String(size) })
  return apiFetch<OnurimApplicationPage>(`/api/onurim-application/applications?${params}`)
}

export function approveOnurimApplication(id: number, type: OnurimCompanyType): Promise<OnurimApplicationDetail> {
  return apiFetch<OnurimApplicationDetail>(`/api/onurim-application/applications/${id}/approve`, { method: 'POST', body: { type } })
}

export function rejectOnurimApplication(id: number, reason: string): Promise<OnurimApplicationDetail> {
  return apiFetch<OnurimApplicationDetail>(`/api/onurim-application/applications/${id}/reject`, { method: 'POST', body: { reason } })
}
