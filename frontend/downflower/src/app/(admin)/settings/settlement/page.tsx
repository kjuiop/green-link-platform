'use client'

import { useState, useEffect, useCallback } from 'react'
import { useRouter } from 'next/navigation'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Badge } from '@/components/ui/badge'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Search } from 'lucide-react'
import {
  fetchSettingsSettlements,
  completeSettingsSettlement,
  cancelSettingsSettlement,
  SettlementSummary,
  SettlementType,
} from '@/lib/api/settlementApi'

export const formatKRW = (n: number) => n.toLocaleString('ko-KR') + '원'

type ViewTab = '전체' | '수주사별' | '발주사별' | '수발주사별'

const deduction = (n: number) => (n > 0 ? `-${formatKRW(n)}` : '-')

const formatSigned = (n: number) => (n < 0 ? '-' : n > 0 ? '+' : '') + formatKRW(Math.abs(n))

function SummaryCard({ label, value, tone, big }: { label: string; value: string; tone?: 'blue'; big?: boolean }) {
  const blue = tone === 'blue'
  return (
    <Card>
      <CardHeader className="pb-1 pt-3">
        <CardTitle className={`text-xs font-medium ${blue ? 'text-blue-600' : 'text-gray-500'}`}>{label}</CardTitle>
      </CardHeader>
      <CardContent className="pb-3">
        <p className={`${big ? 'text-2xl' : 'text-xl'} font-bold ${blue ? 'text-blue-700' : 'text-gray-800'}`}>{value}</p>
      </CardContent>
    </Card>
  )
}

function today() {
  return new Date().toISOString().slice(0, 10)
}

function firstDayOfMonth() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-01`
}

function companyTypeLabel(t: string) {
  if (t === 'VENDOR') return '수주사'
  if (t === 'ORDERING') return '발주사'
  if (t === 'BOTH') return '둘다'
  return t
}

export default function AdminSettlementPage() {
  const router = useRouter()
  const [from, setFrom] = useState(firstDayOfMonth())
  const [to, setTo] = useState(today())
  const [search, setSearch] = useState('')
  const [tab, setTab] = useState<ViewTab>('전체')
  const [summaries, setSummaries] = useState<SettlementSummary[]>([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  const tabToType: Record<ViewTab, SettlementType> = { '전체': 'ALL', '수주사별': 'VENDOR', '발주사별': 'ORDERING', '수발주사별': 'BOTH' }
  const settlementType = tabToType[tab]

  const load = useCallback(() => {
    if (!from || !to) return
    setLoading(true)
    setError('')
    fetchSettingsSettlements(from, to, settlementType)
      .then(setSummaries)
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false))
  }, [from, to, settlementType])

  useEffect(() => { load() }, [load])

  const displayed = search.trim()
    ? summaries.filter((v) => v.companyName.includes(search.trim()))
    : summaries

  const isVendorTab = tab === '수주사별'
  const isOrderingTab = tab === '발주사별'
  const isBothTab = tab === '수발주사별'
  const isAllTab = tab === '전체'

  const colSpan = isBothTab ? 8 : isAllTab ? 7 : 7
  const sum = (list: SettlementSummary[], pick: (v: SettlementSummary) => number) => list.reduce((acc, v) => acc + pick(v), 0)
  const orderingOnly = summaries.filter((v) => v.companyType === 'ORDERING')
  const vendorOnly = summaries.filter((v) => v.companyType === 'VENDOR')
  const totalCount = sum(summaries, (v) => v.count)
  const settledCount = summaries.filter((v) => v.completed).length
  const bothNet = (v: SettlementSummary) => v.vendorAmountTotal - v.orderingSettlementTotal

  function goToDetail(s: SettlementSummary, typeOverride?: SettlementType) {
    const type = typeOverride ?? settlementType
    router.push(
      `/settings/settlement/${s.companyId}?from=${from}&to=${to}&type=${type}&name=${encodeURIComponent(s.companyName)}`
    )
  }

  function resolveTypeForCompany(companyType: string): SettlementType {
    return companyType === 'ORDERING' ? 'ORDERING' : 'VENDOR'
  }

  async function toggleSettled(s: SettlementSummary) {
    try {
      if (s.completed) {
        await cancelSettingsSettlement(s.companyId, from, to, settlementType)
      } else {
        await completeSettingsSettlement(s.companyId, from, to, settlementType)
      }
      load()
    } catch (e) {
      alert(e instanceof Error ? e.message : '처리에 실패했습니다.')
    }
  }

  return (
    <div className="space-y-4">
      <h1 className="text-xl font-bold">정산관리</h1>

      {/* 필터 */}
      <div className="flex flex-wrap items-end gap-2 rounded-lg border bg-white p-4">
        <div>
          <p className="mb-1 text-xs text-gray-500">시작일</p>
          <Input type="date" value={from} onChange={(e) => setFrom(e.target.value)} className="w-36" />
        </div>
        <span className="mb-2 text-gray-400">~</span>
        <div>
          <p className="mb-1 text-xs text-gray-500">종료일</p>
          <Input type="date" value={to} onChange={(e) => setTo(e.target.value)} className="w-36" />
        </div>
        <div className="relative">
          <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-gray-400" />
          <Input
            placeholder="업체명 검색"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            className="w-40 pl-8"
          />
        </div>
      </div>

      {/* 탭 */}
      <div className="flex gap-1 rounded-lg border bg-white p-1 w-fit">
        {(['전체', '수주사별', '발주사별', '수발주사별'] as ViewTab[]).map((t) => (
          <button
            key={t}
            onClick={() => { setTab(t); setSearch('') }}
            className={`rounded-md px-4 py-1.5 text-sm font-medium transition-colors ${
              tab === t ? 'bg-green-600 text-white' : 'text-gray-600 hover:bg-gray-100'
            }`}
          >
            {t}
          </button>
        ))}
      </div>

      {/* 요약 카드 */}
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4 lg:grid-cols-6">
        <SummaryCard label="배송완료 건수" value={`${totalCount}`} big />
        {isAllTab && (
          <>
            <SummaryCard label="발주금액 합계" value={formatKRW(sum(orderingOnly, (v) => v.orderAmountTotal))} />
            <SummaryCard label="수수료 감면 합계" value={formatKRW(sum(orderingOnly, (v) => v.orderingDiscountTotal))} />
            <SummaryCard label="수수료 합계" value={formatKRW(sum(vendorOnly, (v) => v.vendorFeeTotal))} />
            <SummaryCard label="정산금액 합계" value={formatKRW(sum(vendorOnly, (v) => v.vendorAmountTotal))} tone="blue" />
          </>
        )}
        {isVendorTab && (
          <>
            <SummaryCard label="수주금액 합계" value={formatKRW(sum(summaries, (v) => v.vendorGrossTotal))} />
            <SummaryCard label="수수료 합계" value={formatKRW(sum(summaries, (v) => v.vendorFeeTotal))} />
            <SummaryCard label="정산금액 합계" value={formatKRW(sum(summaries, (v) => v.vendorAmountTotal))} tone="blue" />
          </>
        )}
        {isOrderingTab && (
          <>
            <SummaryCard label="발주금액 합계" value={formatKRW(sum(summaries, (v) => v.orderAmountTotal))} />
            <SummaryCard label="수수료 감면 합계" value={formatKRW(sum(summaries, (v) => v.orderingDiscountTotal))} />
            <SummaryCard label="정산금액 합계" value={formatKRW(sum(summaries, (v) => v.orderingSettlementTotal))} tone="blue" />
          </>
        )}
        {isBothTab && (
          <>
            <SummaryCard label="수주 정산금액 합계" value={formatKRW(sum(summaries, (v) => v.vendorAmountTotal))} tone="blue" />
            <SummaryCard label="발주 정산금액 합계" value={formatKRW(sum(summaries, (v) => v.orderingSettlementTotal))} />
            <SummaryCard label="순정산 합계" value={formatSigned(sum(summaries, bothNet))} />
          </>
        )}
        <Card>
          <CardHeader className="pb-1 pt-3"><CardTitle className="text-xs font-medium text-green-600">정산완료</CardTitle></CardHeader>
          <CardContent className="pb-3">
            <p className="text-2xl font-bold text-green-700">
              {settledCount} <span className="text-sm font-normal text-gray-400">/ {summaries.length}</span>
            </p>
          </CardContent>
        </Card>
      </div>

      {/* 에러 */}
      {error && <p className="text-sm text-red-500">{error}</p>}

      {/* 테이블 */}
      <div className="rounded-lg border bg-white">
        <Table>
          <TableHeader>
            {isBothTab ? (
              <TableRow>
                <TableHead>업체명</TableHead>
                <TableHead className="text-right">수주금액</TableHead>
                <TableHead className="text-right">수수료</TableHead>
                <TableHead className="text-right">수주 정산금액</TableHead>
                <TableHead className="text-right">발주금액</TableHead>
                <TableHead className="text-right">수수료 감면</TableHead>
                <TableHead className="text-right">발주 정산금액</TableHead>
                <TableHead className="text-right">순정산 (수주−발주)</TableHead>
              </TableRow>
            ) : isAllTab ? (
              <TableRow>
                <TableHead>업체명</TableHead>
                <TableHead>유형</TableHead>
                <TableHead className="text-right">배송완료</TableHead>
                <TableHead className="text-right">총액</TableHead>
                <TableHead className="text-right">수수료</TableHead>
                <TableHead className="text-right">수수료 감면</TableHead>
                <TableHead className="text-right">정산금액</TableHead>
              </TableRow>
            ) : (
              <TableRow>
                <TableHead>업체명</TableHead>
                <TableHead className="text-right">배송완료</TableHead>
                <TableHead className="text-right">{isVendorTab ? '수주금액' : '발주금액'}</TableHead>
                <TableHead className="text-right">{isVendorTab ? '수수료' : '수수료 감면'}</TableHead>
                <TableHead className="text-right">정산금액</TableHead>
                <TableHead className="text-center">상태</TableHead>
                <TableHead className="text-center">처리</TableHead>
              </TableRow>
            )}
          </TableHeader>
          <TableBody>
            {loading ? (
              <TableRow>
                <TableCell colSpan={colSpan} className="py-10 text-center text-sm text-gray-400">불러오는 중...</TableCell>
              </TableRow>
            ) : displayed.length === 0 ? (
              <TableRow>
                <TableCell colSpan={colSpan} className="py-10 text-center text-sm text-gray-400">
                  해당 기간에 배송완료된 주문이 없습니다.
                </TableCell>
              </TableRow>
            ) : isBothTab ? (
              displayed.map((v) => {
                const net = bothNet(v)
                return (
                  <TableRow key={v.companyId} className="hover:bg-gray-50">
                    <TableCell>
                      <button
                        type="button"
                        className="font-medium text-blue-600 hover:underline"
                        onClick={() => goToDetail(v, 'VENDOR')}
                      >
                        {v.companyName}
                      </button>
                    </TableCell>
                    <TableCell className="text-right text-sm text-gray-700">{formatKRW(v.vendorGrossTotal)}</TableCell>
                    <TableCell className="text-right text-sm text-gray-500">{deduction(v.vendorFeeTotal)}</TableCell>
                    <TableCell className="text-right text-sm font-medium text-blue-700">{formatKRW(v.vendorAmountTotal)}</TableCell>
                    <TableCell className="text-right text-sm text-gray-700">
                      <button type="button" className="hover:underline" onClick={() => goToDetail(v, 'ORDERING')}>
                        {formatKRW(v.orderAmountTotal)}
                      </button>
                    </TableCell>
                    <TableCell className="text-right text-sm text-gray-500">{deduction(v.orderingDiscountTotal)}</TableCell>
                    <TableCell className="text-right text-sm text-gray-800">{formatKRW(v.orderingSettlementTotal)}</TableCell>
                    <TableCell className={`text-right text-sm font-semibold ${net < 0 ? 'text-red-600' : 'text-green-700'}`}>
                      {formatSigned(net)}
                    </TableCell>
                  </TableRow>
                )
              })
            ) : isAllTab ? (
              displayed.map((v) => {
                const ordering = v.companyType === 'ORDERING'
                return (
                  <TableRow key={v.companyId} className="hover:bg-gray-50">
                    <TableCell>
                      <button
                        type="button"
                        className="font-medium text-blue-600 hover:underline"
                        onClick={() => goToDetail(v, resolveTypeForCompany(v.companyType))}
                      >
                        {v.companyName}
                      </button>
                    </TableCell>
                    <TableCell className="text-sm text-gray-500">{companyTypeLabel(v.companyType)}</TableCell>
                    <TableCell className="text-right text-sm">{v.count}건</TableCell>
                    <TableCell className="text-right text-sm">{formatKRW(ordering ? v.orderAmountTotal : v.vendorGrossTotal)}</TableCell>
                    <TableCell className="text-right text-sm text-gray-500">{ordering ? '-' : deduction(v.vendorFeeTotal)}</TableCell>
                    <TableCell className="text-right text-sm text-gray-500">{ordering ? deduction(v.orderingDiscountTotal) : '-'}</TableCell>
                    <TableCell className="text-right text-sm font-medium">
                      {formatKRW(ordering ? v.orderingSettlementTotal : v.vendorAmountTotal)}
                    </TableCell>
                  </TableRow>
                )
              })
            ) : (
              displayed.map((v) => (
                <TableRow key={v.companyId} className="hover:bg-gray-50">
                  <TableCell>
                    <button
                      type="button"
                      className="font-medium text-blue-600 hover:underline"
                      onClick={() => goToDetail(v)}
                    >
                      {v.companyName}
                    </button>
                  </TableCell>
                  <TableCell className="text-right text-sm">{v.count}건</TableCell>
                  <TableCell className="text-right text-sm text-gray-700">
                    {formatKRW(isVendorTab ? v.vendorGrossTotal : v.orderAmountTotal)}
                  </TableCell>
                  <TableCell className="text-right text-sm text-gray-500">
                    {deduction(isVendorTab ? v.vendorFeeTotal : v.orderingDiscountTotal)}
                  </TableCell>
                  <TableCell className={`text-right text-sm font-medium ${isVendorTab ? 'text-blue-700' : 'text-gray-800'}`}>
                    {formatKRW(isVendorTab ? v.vendorAmountTotal : v.orderingSettlementTotal)}
                  </TableCell>
                  <TableCell className="text-center">
                    <Badge
                      variant="outline"
                      className={
                        v.completed
                          ? 'border-green-200 bg-green-50 text-green-700'
                          : 'border-orange-200 bg-orange-50 text-orange-700'
                      }
                    >
                      {v.completed ? '정산완료' : '미정산'}
                    </Badge>
                  </TableCell>
                  <TableCell className="text-center">
                    <Button
                      size="sm"
                      variant={v.completed ? 'outline' : 'default'}
                      className={
                        v.completed
                          ? 'h-7 border-gray-300 text-xs text-gray-500'
                          : 'h-7 bg-blue-600 text-xs hover:bg-blue-700'
                      }
                      onClick={() => toggleSettled(v)}
                    >
                      {v.completed ? '완료취소' : '정산완료'}
                    </Button>
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>
      </div>
    </div>
  )
}
