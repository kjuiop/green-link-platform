'use client'

import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Skeleton } from '@/components/ui/skeleton'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { fetchAuditLogs } from '@/lib/api/auditApi'
import { fetchCompanyOverviews } from '@/lib/api/companyApi'
import { useSession } from '@/lib/useSession'
import { AUDIT_ROLE_LABEL, AUDIT_TARGET_LABEL, type AuditLogItem, type AuditLogPage } from '@/types/audit'
import type { CompanyOverview } from '@/types/company'

const SELECT_CLASS = 'h-8 rounded-md border border-gray-200 bg-white px-2 text-sm'
const PAGE_SIZE = 50

function dateTime(value: string): string {
  return value.replace('T', ' ').slice(0, 19)
}

function actor(item: AuditLogItem): string {
  if (!item.actorAdminId) return '시스템'
  const name = item.actorName ? `${item.actorName}(${item.actorLoginId})` : `#${item.actorAdminId}`
  return item.actorRole ? `${name} · ${AUDIT_ROLE_LABEL[item.actorRole]}` : name
}

function target(item: AuditLogItem): string {
  if (!item.targetType) return '-'
  const type = AUDIT_TARGET_LABEL[item.targetType] ?? item.targetType
  if (item.targetLabel) return `${type} ${item.targetLabel}`
  return item.targetId ? `${type} #${item.targetId}` : type
}

/** 감사 로그 — 누가·언제·무엇을 바꿨나(#1068). 슈퍼는 전체, 파트너는 자기 회사 */
export default function AuditLogsPage() {
  const { session } = useSession()
  const isSuper = session?.role === 'SUPER_ADMIN'

  const [companies, setCompanies] = useState<CompanyOverview[]>([])
  const [companyId, setCompanyId] = useState<number | null>(null)
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const [action, setAction] = useState('')
  const [page, setPage] = useState(0)
  /** 목록 다시 읽기: 검색·필터를 같은 값으로 다시 눌러도 목록을 비운 채 두지 않는다 */
  const [listKey, setListKey] = useState(0)
  const [reloadKey, setReloadKey] = useState(0)

  const [data, setData] = useState<AuditLogPage | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    if (!isSuper) return
    fetchCompanyOverviews().then(setCompanies).catch(() => setCompanies([]))
  }, [isSuper])

  useEffect(() => {
    if (!session) return
    let cancelled = false
    fetchAuditLogs({ companyId, from, to, action, page, size: PAGE_SIZE })
      .then((result) => {
        if (cancelled) return
        setData(result)
        setError('')
      })
      .catch((e) => { if (!cancelled) setError(e instanceof Error ? e.message : '감사 로그를 불러오지 못했습니다.') })
    return () => { cancelled = true }
  }, [session, companyId, from, to, action, page, reloadKey, listKey])

  function changeFilter(apply: () => void) {
    apply()
    setPage(0)
    setData(null)
    // 조건이 그대로여도 목록을 다시 읽는다(#1204)
    setListKey((k) => k + 1)
  }

  const items = data?.items ?? []
  const totalPages = data ? Math.max(1, Math.ceil(data.total / data.size)) : 1

  return (
    <div className="space-y-4">
      <h1 className="text-xl font-bold">감사 로그</h1>

      <Card>
        <CardContent className="space-y-3">
          <div className="flex flex-wrap items-center gap-2">
            {isSuper && (
              <select
                aria-label="회사 선택"
                className={SELECT_CLASS}
                value={companyId ?? ''}
                onChange={(e) => changeFilter(() => setCompanyId(e.target.value ? Number(e.target.value) : null))}
              >
                <option value="">전체 회사</option>
                {companies.map((c) => (
                  <option key={c.companyId} value={c.companyId}>{c.companyName ?? `회사 #${c.companyId}`}</option>
                ))}
              </select>
            )}
            <select
              aria-label="행위 선택"
              className={SELECT_CLASS}
              value={action}
              onChange={(e) => changeFilter(() => setAction(e.target.value))}
            >
              <option value="">전체 행위</option>
              {(data?.actions ?? []).map((a) => (
                <option key={a.value} value={a.value}>{a.label}</option>
              ))}
            </select>
            <Input
              type="date"
              aria-label="시작일"
              className="h-8 w-36"
              value={from}
              onChange={(e) => changeFilter(() => setFrom(e.target.value))}
            />
            <span className="text-sm text-gray-400">~</span>
            <Input
              type="date"
              aria-label="종료일"
              className="h-8 w-36"
              value={to}
              onChange={(e) => changeFilter(() => setTo(e.target.value))}
            />
            <Button
              size="sm"
              variant="outline"
              className="ml-auto"
              onClick={() => { setData(null); setReloadKey((k) => k + 1) }}
            >
              새로고침
            </Button>
          </div>
          <p className="text-xs text-gray-400">
            관리자·브랜드·메뉴 권한·설정·판매가·고객 메모·주문 처리 변경이 남아요. 설정과 키는 값 없이 저장·삭제 여부만 남겨요.
            {isSuper ? '' : ' 우리 회사에서 일어난 변경만 보여요.'}
          </p>
        </CardContent>
      </Card>

      <Card>
        <CardContent>
          {error ? (
            <p className="py-8 text-center text-sm text-red-500">{error}</p>
          ) : data === null ? (
            <div className="space-y-2">
              <Skeleton className="h-10 w-full" />
              <Skeleton className="h-10 w-full" />
              <Skeleton className="h-10 w-full" />
            </div>
          ) : items.length === 0 ? (
            <p className="py-8 text-center text-sm text-gray-400">기록이 없습니다.</p>
          ) : (
            <div className="overflow-x-auto">
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead className="whitespace-nowrap">시각</TableHead>
                    <TableHead>관리자</TableHead>
                    <TableHead>행위</TableHead>
                    <TableHead>대상</TableHead>
                    <TableHead>내용</TableHead>
                    <TableHead>IP</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {items.map((item) => (
                    <TableRow key={item.id}>
                      <TableCell className="whitespace-nowrap text-xs text-gray-500">{dateTime(item.at)}</TableCell>
                      <TableCell className="whitespace-nowrap text-sm">{actor(item)}</TableCell>
                      <TableCell className="whitespace-nowrap text-sm font-medium">{item.actionLabel}</TableCell>
                      <TableCell className="whitespace-nowrap text-sm">{target(item)}</TableCell>
                      <TableCell className="min-w-60 break-words text-sm">{item.summary ?? '-'}</TableCell>
                      <TableCell className="whitespace-nowrap text-xs text-gray-400">{item.ip ?? '-'}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
          )}

          {data && data.total > 0 && (
            <div className="mt-3 flex items-center justify-between text-xs text-gray-500">
              <span>총 {data.total.toLocaleString('ko-KR')}건</span>
              <div className="flex items-center gap-2">
                <Button size="sm" variant="outline" disabled={page === 0} onClick={() => { setData(null); setPage((p) => p - 1) }}>
                  이전
                </Button>
                <span>{page + 1} / {totalPages}</span>
                <Button
                  size="sm"
                  variant="outline"
                  disabled={page + 1 >= totalPages}
                  onClick={() => { setData(null); setPage((p) => p + 1) }}
                >
                  다음
                </Button>
              </div>
            </div>
          )}
        </CardContent>
      </Card>
    </div>
  )
}
