'use client'

import Link from 'next/link'
import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Skeleton } from '@/components/ui/skeleton'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { fetchBrands } from '@/lib/api/brandApi'
import { fetchMonthlyLedger } from '@/lib/api/ledgerApi'
import { useSession } from '@/lib/useSession'
import type { Brand } from '@/types/brand'
import type { MonthlyLedger } from '@/types/ledger'
import { CUSTOMER_ORDER_STATUS_LABEL, type CustomerOrderStatus } from '@/types/order'

const SELECT_CLASS = 'h-8 rounded-md border border-gray-200 bg-white px-2 text-sm'
const PAGE_SIZE = 50
const MONTH_PATTERN = /^\d{4}-(0[1-9]|1[0-2])$/

const won = (n: number) => `${n.toLocaleString('ko-KR')}원`
const signed = (n: number) => (n < 0 ? `−${won(-n)}` : won(n))
const day = (iso: string) => iso.slice(5, 10).replace('-', '.')

function thisMonth(): string {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}

function shiftMonth(month: string, delta: number): string {
  const [y, m] = month.split('-').map(Number)
  const d = new Date(y, m - 1 + delta, 1)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}

function SummaryCard({ title, value, sub, tone }: { title: string; value: string; sub?: string; tone?: string }) {
  return (
    <Card>
      <CardContent className="py-4">
        <p className="text-xs text-gray-500">{title}</p>
        <p className={`mt-1 text-xl font-bold ${tone ?? ''}`}>{value}</p>
        {sub && <p className="mt-1 text-xs text-gray-500">{sub}</p>}
      </CardContent>
    </Card>
  )
}

/**
 * 장부 — 매출·원가·이익(#1111). 숫자는 장부 기록(쌓기만 함)의 그 달 합계.
 * 지난 달 주문을 이번 달에 취소·수정하면 이번 달에 차액이 잡힌다. 원가 미등록 주문이 있으면 이익은 확정 값이 아니다.
 */
export default function LedgerPage() {
  const { session } = useSession()
  const [brands, setBrands] = useState<Brand[] | null>(null)
  const [brandId, setBrandId] = useState<number | null>(null)
  const [month, setMonth] = useState(thisMonth)
  const [page, setPage] = useState(0)
  /** 목록 다시 읽기: 검색·필터를 같은 값으로 다시 눌러도 목록을 비운 채 두지 않는다 */
  const [listKey, setListKey] = useState(0)
  const [data, setData] = useState<MonthlyLedger | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    if (!session) return
    let cancelled = false
    fetchBrands()
      .then((result) => {
        if (cancelled) return
        setBrands(result)
        setBrandId((current) => current ?? result[0]?.id ?? null)
      })
      .catch(() => { if (!cancelled) setError('브랜드를 불러오지 못했습니다.') })
    return () => { cancelled = true }
  }, [session])

  useEffect(() => {
    if (brandId === null) return
    let cancelled = false
    fetchMonthlyLedger(brandId, month, page, PAGE_SIZE)
      .then((result) => {
        if (cancelled) return
        setData(result)
        setError('')
      })
      .catch((e) => { if (!cancelled) setError(e instanceof Error ? e.message : '장부를 불러오지 못했습니다.') })
    return () => { cancelled = true }
  }, [brandId, month, page, listKey])

  function change(apply: () => void) {
    apply()
    setPage(0)
    setData(null)
    // 조건이 그대로여도 목록을 다시 읽는다(#1204)
    setListKey((k) => k + 1)
  }

  const totalPages = data ? Math.max(1, Math.ceil(data.orderCount / PAGE_SIZE)) : 1
  const margin = data && data.sale > 0 ? Math.round((data.grossProfit / data.sale) * 1000) / 10 : null

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h1 className="text-xl font-bold">매출·이익</h1>
        <div className="flex items-center gap-2">
          {brands && brands.length > 1 && (
            <select
              aria-label="브랜드 선택"
              className={SELECT_CLASS}
              value={brandId ?? ''}
              onChange={(e) => change(() => setBrandId(Number(e.target.value)))}
            >
              {brands.map((b) => (
                <option key={b.id} value={b.id}>{b.name}</option>
              ))}
            </select>
          )}
          <Button size="sm" variant="outline" aria-label="이전 달" onClick={() => change(() => setMonth((m) => shiftMonth(m, -1)))}>◀</Button>
          <input
            type="month"
            aria-label="월"
            className={SELECT_CLASS}
            value={month}
            onChange={(e) => {
              // month 입력을 지원하지 않는 브라우저는 글자 입력칸 — 완성된 YYYY-MM 일 때만 바꾼다
              const v = e.target.value
              if (MONTH_PATTERN.test(v)) change(() => setMonth(v))
            }}
          />
          <Button size="sm" variant="outline" aria-label="다음 달" onClick={() => change(() => setMonth((m) => shiftMonth(m, 1)))}>▶</Button>
        </div>
      </div>

      {error ? (
        <Card><CardContent className="py-8 text-center text-sm text-red-500">{error}</CardContent></Card>
      ) : brands !== null && brands.length === 0 ? (
        <Card><CardContent className="py-8 text-center text-sm text-gray-500">브랜드가 없습니다.</CardContent></Card>
      ) : (
        <>
          <div className="grid grid-cols-2 gap-4 lg:grid-cols-5">
            <SummaryCard title="매출" value={data ? signed(data.sale) : '-'} sub={data ? `주문 ${data.orderCount}건` : undefined} tone="text-blue-600" />
            <SummaryCard title="원가(온우림 발주)" value={data ? signed(data.cost) : '-'} />
            <SummaryCard
              title="매출총이익"
              value={data ? signed(data.grossProfit) : '-'}
              sub={data ? (data.profitConfirmed ? (margin === null ? undefined : `이익률 ${margin}%`) : '원가 미등록이 있어 확정 아님') : undefined}
              tone={data && !data.profitConfirmed ? 'text-amber-600' : 'text-green-700'}
            />
            <SummaryCard
              title="원가 미등록"
              value={data ? `${data.costMissingCount}건` : '-'}
              sub="발주 전·자체 상품 주문 등 원가 기록이 없는 주문"
              tone={data && data.costMissingCount > 0 ? 'text-red-600' : undefined}
            />
            <SummaryCard
              title="이 달 입금"
              value={data ? won(data.depositTotal) : '-'}
              sub="입금일 기준(매출월과 따로)"
            />
          </div>

          <Card>
            <CardContent className="p-0">
              {data === null ? (
                <div className="space-y-2 p-4">{[0, 1, 2].map((i) => <Skeleton key={i} className="h-8 w-full" />)}</div>
              ) : data.rows.length === 0 ? (
                <p className="py-8 text-center text-sm text-gray-500">이 달 장부 기록이 없습니다.</p>
              ) : (
                <Table>
                  <TableHeader>
                    <TableRow>
                      <TableHead>주문번호</TableHead>
                      <TableHead>접수</TableHead>
                      <TableHead>배송</TableHead>
                      <TableHead>주문자</TableHead>
                      <TableHead>상태</TableHead>
                      <TableHead className="text-right">이 달 매출</TableHead>
                      <TableHead className="text-right">이 달 원가</TableHead>
                      <TableHead className="text-right">주문 이익(누적)</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {data.rows.map((r) => (
                      <TableRow key={r.orderId}>
                        <TableCell className="whitespace-nowrap">
                          <Link
                            className="text-blue-600 underline"
                            href={`/orders?brandId=${brandId}&tab=ALL&keyword=${encodeURIComponent(r.orderNo)}`}
                          >
                            {r.orderNo}
                          </Link>
                        </TableCell>
                        <TableCell className="whitespace-nowrap">{day(r.createdAt)}</TableCell>
                        <TableCell className="whitespace-nowrap">{day(r.deliveryAt)}</TableCell>
                        <TableCell>{r.ordererName}</TableCell>
                        <TableCell className="whitespace-nowrap">
                          {CUSTOMER_ORDER_STATUS_LABEL[r.orderStatus as CustomerOrderStatus] ?? r.orderStatus}
                        </TableCell>
                        <TableCell className="whitespace-nowrap text-right">{signed(r.monthSale)}</TableCell>
                        <TableCell className="whitespace-nowrap text-right">{signed(r.monthCost)}</TableCell>
                        <TableCell className="whitespace-nowrap text-right">
                          {r.total.costMissing ? (
                            <span className="text-red-600">원가 미등록</span>
                          ) : (
                            signed(r.total.profit)
                          )}
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              )}
            </CardContent>
          </Card>

          {data && totalPages > 1 && (
            <div className="flex items-center justify-center gap-2 text-sm">
              <Button size="sm" variant="outline" disabled={page === 0} onClick={() => { setData(null); setPage((p) => p - 1) }}>이전</Button>
              <span>{page + 1} / {totalPages}</span>
              <Button size="sm" variant="outline" disabled={page + 1 >= totalPages} onClick={() => { setData(null); setPage((p) => p + 1) }}>다음</Button>
            </div>
          )}
        </>
      )}
    </div>
  )
}
