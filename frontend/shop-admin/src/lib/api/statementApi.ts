import { apiFetch } from './client'
import type { StatementList } from '@/types/statement'

/** 월말 거래명세표(#1201) — 입금·미수 메뉴 권한 */
const base = (brandId: number) => `/api/brands/${brandId}/deposits`

export function fetchStatements(brandId: number, customerId: number, month: string): Promise<StatementList> {
  return apiFetch<StatementList>(`${base(brandId)}/customers/${customerId}/statements?month=${month}`)
}

export function issueStatement(brandId: number, customerId: number, month: string, orderIds: number[],
  externalNo: string, memo: string): Promise<StatementList> {
  return apiFetch<StatementList>(`${base(brandId)}/customers/${customerId}/statements`, {
    method: 'POST', body: { month, orderIds, externalNo, memo },
  })
}

export function voidStatement(brandId: number, statementId: number, reason: string): Promise<StatementList> {
  return apiFetch<StatementList>(`${base(brandId)}/statements/${statementId}/void`, { method: 'POST', body: { reason } })
}

export function markStatementDelivered(brandId: number, statementId: number, delivered: boolean): Promise<StatementList> {
  return apiFetch<StatementList>(`${base(brandId)}/statements/${statementId}/delivery`, { method: 'POST', body: { delivered } })
}
