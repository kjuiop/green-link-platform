'use client'

import Link from 'next/link'
import { useEffect, useState } from 'react'
import { DepositDetailDialog } from '@/components/deposits/DepositDetailDialog'
import { DepositDialog } from '@/components/deposits/DepositDialog'
import { CustomerPicker } from '@/components/customers/CustomerPicker'
import { day, errorMessage, won } from '@/components/deposits/depositFormat'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Skeleton } from '@/components/ui/skeleton'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { fetchBrands } from '@/lib/api/brandApi'
import { fetchDeposits, fetchPrepaid, fetchReceivables } from '@/lib/api/depositApi'
import { useSession } from '@/lib/useSession'
import type { Brand } from '@/types/brand'
import { DEPOSIT_METHOD_LABEL, type Deposit, type DepositList, type PrepaidList, type ReceivableList } from '@/types/deposit'
import { CUSTOMER_ORDER_STATUS_LABEL, type CustomerOrderStatus } from '@/types/order'

const SELECT_CLASS = 'h-8 rounded-md border border-gray-200 bg-white px-2 text-sm'
const PAGE_SIZE = 50
const MONTH_PATTERN = /^\d{4}-(0[1-9]|1[0-2])$/

type Tab = 'DEPOSITS' | 'RECEIVABLES' | 'PREPAID'

function thisMonth(): string {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}

function shiftMonth(month: string, delta: number): string {
  const [y, m] = month.split('-').map(Number)
  const d = new Date(y, m - 1 + delta, 1)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}

function Pager({ page, totalPages, onMove }: { page: number; totalPages: number; onMove: (p: number) => void }) {
  if (totalPages <= 1) return null
  return (
    <div className="flex items-center justify-center gap-2 text-sm">
      <Button size="sm" variant="outline" disabled={page === 0} onClick={() => onMove(page - 1)}>이전</Button>
      <span>{page + 1} / {totalPages}</span>
      <Button size="sm" variant="outline" disabled={page + 1 >= totalPages} onClick={() => onMove(page + 1)}>다음</Button>
    </div>
  )
}

/**
 * 입금·미수(#1113). 입금 탭은 입금일 기준 월 목록(매출월과 따로 — T-021), 미수 탭은 미수가 남은 주문(오래된 순).
 * AI flower(PG 결제) 주문은 미수 대상이 아니다. 선수금 탭은 고객별 정상 입금 미배분 합(#1119).
 */
export default function DepositsPage() {
  const { session } = useSession()
  const [brands, setBrands] = useState<Brand[] | null>(null)
  const [brandId, setBrandId] = useState<number | null>(null)
  const [tab, setTab] = useState<Tab>('DEPOSITS')
  const [reload, setReload] = useState(0)
  const [error, setError] = useState('')

  // 입금 탭
  const [month, setMonth] = useState(thisMonth)
  const [page, setPage] = useState(0)
  const [deposits, setDeposits] = useState<DepositList | null>(null)
  const [selected, setSelected] = useState<Deposit | null>(null)

  // 미수 탭
  const [customer, setCustomer] = useState<{ id: number; name: string } | null>(null)
  const [rPage, setRPage] = useState(0)
  const [receivables, setReceivables] = useState<ReceivableList | null>(null)

  // 선수금 탭
  const [pPage, setPPage] = useState(0)
  const [prepaid, setPrepaid] = useState<PrepaidList | null>(null)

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
    if (brandId === null || tab !== 'DEPOSITS') return
    let cancelled = false
    fetchDeposits(brandId, month, page, PAGE_SIZE)
      .then((r) => { if (!cancelled) { setDeposits(r); setError('') } })
      .catch((e) => { if (!cancelled) setError(errorMessage(e, '입금을 불러오지 못했습니다.')) })
    return () => { cancelled = true }
  }, [brandId, tab, month, page, reload])

  useEffect(() => {
    if (brandId === null || tab !== 'RECEIVABLES') return
    let cancelled = false
    fetchReceivables(brandId, customer?.id ?? null, rPage, PAGE_SIZE)
      .then((r) => { if (!cancelled) { setReceivables(r); setError('') } })
      .catch((e) => { if (!cancelled) setError(errorMessage(e, '미수를 불러오지 못했습니다.')) })
    return () => { cancelled = true }
  }, [brandId, tab, customer, rPage, reload])

  useEffect(() => {
    if (brandId === null || tab !== 'PREPAID') return
    let cancelled = false
    fetchPrepaid(brandId, pPage, PAGE_SIZE)
      .then((r) => { if (!cancelled) { setPrepaid(r); setError('') } })
      .catch((e) => { if (!cancelled) setError(errorMessage(e, '선수금을 불러오지 못했습니다.')) })
    return () => { cancelled = true }
  }, [brandId, tab, pPage, reload])

  function changeMonth(next: string) {
    setMonth(next)
    setPage(0)
    setDeposits(null)
  }

  function refresh() {
    setDeposits(null)
    setReceivables(null)
    setPrepaid(null)
    setReload((n) => n + 1)
  }

  const totalPages = deposits ? Math.max(1, Math.ceil(deposits.totalCount / PAGE_SIZE)) : 1
  const pTotalPages = prepaid ? Math.max(1, Math.ceil(prepaid.totalCount / PAGE_SIZE)) : 1
  const rTotalPages = receivables ? Math.max(1, Math.ceil(receivables.totalCount / PAGE_SIZE)) : 1

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h1 className="text-xl font-bold">입금·미수</h1>
        <div className="flex items-center gap-2">
          {brands && brands.length > 1 && (
            <select
              aria-label="브랜드 선택"
              className={SELECT_CLASS}
              value={brandId ?? ''}
              onChange={(e) => {
                setBrandId(Number(e.target.value))
                setPage(0)
                setRPage(0)
                setCustomer(null)
                setPPage(0)
                setDeposits(null)
                setReceivables(null)
                setPrepaid(null)
              }}
            >
              {brands.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
            </select>
          )}
          {brandId !== null && <DepositDialog brandId={brandId} onSaved={refresh} />}
        </div>
      </div>

      <div className="flex gap-1 border-b border-gray-200" role="tablist">
        {([['DEPOSITS', '입금'], ['RECEIVABLES', '미수'], ['PREPAID', '선수금']] as const).map(([key, label]) => (
          <button
            key={key}
            type="button"
            role="tab"
            aria-selected={tab === key}
            className={`px-4 py-2 text-sm ${tab === key ? 'border-b-2 border-blue-600 font-semibold text-blue-600' : 'text-gray-500'}`}
            onClick={() => setTab(key)}
          >
            {label}
          </button>
        ))}
      </div>

      {error ? (
        <Card><CardContent className="py-8 text-center text-sm text-red-500">{error}</CardContent></Card>
      ) : brands !== null && brands.length === 0 ? (
        <Card><CardContent className="py-8 text-center text-sm text-gray-500">브랜드가 없습니다.</CardContent></Card>
      ) : tab === 'PREPAID' ? (
        <>
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="text-xs text-gray-500">고객이 정해진 정상 입금의 미배분 합이에요. 주문 상세 [선수금으로 결제]로 쓰거나 입금 상세에서 환불을 기록해요.</p>
            <p className="text-sm">
              선수금 합계 <b className="text-purple-700">{prepaid ? won(prepaid.totalBalance) : '-'}</b>
              <span className="ml-1 text-xs text-gray-500">{prepaid ? `${prepaid.totalCount}명` : ''}</span>
            </p>
          </div>
          <Card>
            <CardContent className="p-0">
              {prepaid === null ? (
                <div className="space-y-2 p-4">{[0, 1, 2].map((i) => <Skeleton key={i} className="h-8 w-full" />)}</div>
              ) : prepaid.items.length === 0 ? (
                <p className="py-8 text-center text-sm text-gray-500">선수금이 남은 고객이 없습니다.</p>
              ) : (
                <Table>
                  <TableHeader>
                    <TableRow>
                      <TableHead>고객</TableHead>
                      <TableHead className="text-right">선수금</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {prepaid.items.map((p) => (
                      <TableRow key={p.customerId}>
                        <TableCell>
                          <Link className="text-blue-600 underline" href={`/customers?brandId=${brandId}&customerId=${p.customerId}`}>
                            {p.customerName ?? `고객 #${p.customerId}`}
                          </Link>
                        </TableCell>
                        <TableCell className="whitespace-nowrap text-right font-semibold text-purple-700">{won(p.balance)}</TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              )}
            </CardContent>
          </Card>
          <Pager page={pPage} totalPages={pTotalPages} onMove={(p) => { setPrepaid(null); setPPage(p) }} />
        </>
      ) : tab === 'DEPOSITS' ? (
        <>
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <Button size="sm" variant="outline" aria-label="이전 달" onClick={() => changeMonth(shiftMonth(month, -1))}>◀</Button>
              <input
                type="month"
                aria-label="입금 월"
                className={SELECT_CLASS}
                value={month}
                onChange={(e) => { if (MONTH_PATTERN.test(e.target.value)) changeMonth(e.target.value) }}
              />
              <Button size="sm" variant="outline" aria-label="다음 달" onClick={() => changeMonth(shiftMonth(month, 1))}>▶</Button>
            </div>
            <p className="text-sm">
              이 달 입금 <b className="text-blue-600">{deposits ? won(deposits.totalAmount) : '-'}</b>
              <span className="ml-1 text-xs text-gray-500">(입금일 기준, 취소 제외)</span>
            </p>
          </div>
          <Card>
            <CardContent className="p-0">
              {deposits === null ? (
                <div className="space-y-2 p-4">{[0, 1, 2].map((i) => <Skeleton key={i} className="h-8 w-full" />)}</div>
              ) : deposits.items.length === 0 ? (
                <p className="py-8 text-center text-sm text-gray-500">이 달 입금이 없습니다.</p>
              ) : (
                <Table>
                  <TableHeader>
                    <TableRow>
                      <TableHead>입금일</TableHead>
                      <TableHead>고객</TableHead>
                      <TableHead>입금자</TableHead>
                      <TableHead>수단</TableHead>
                      <TableHead className="text-right">입금액</TableHead>
                      <TableHead className="text-right">배분</TableHead>
                      <TableHead className="text-right">미배분</TableHead>
                      <TableHead>상태</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {deposits.items.map((d) => {
                      const cancelled = d.status === 'CANCELLED'
                      return (
                        <TableRow key={d.id} className={`cursor-pointer hover:bg-gray-50 ${cancelled ? 'text-gray-400' : ''}`} onClick={() => setSelected(d)}>
                          <TableCell className="whitespace-nowrap">{day(d.receivedOn)}</TableCell>
                          <TableCell>{d.customerName ?? '-'}</TableCell>
                          <TableCell>{d.depositorName ?? '-'}</TableCell>
                          <TableCell className="whitespace-nowrap">{DEPOSIT_METHOD_LABEL[d.method]}</TableCell>
                          <TableCell className={`whitespace-nowrap text-right ${cancelled ? 'line-through' : ''}`}>{won(d.amount)}</TableCell>
                          <TableCell className="whitespace-nowrap text-right">{won(d.allocatedAmount)}</TableCell>
                          <TableCell className={`whitespace-nowrap text-right ${d.unallocatedAmount > 0 ? 'font-semibold text-amber-700' : ''}`}>
                            {won(d.unallocatedAmount)}
                          </TableCell>
                          <TableCell className="whitespace-nowrap">{cancelled ? '취소' : '정상'}</TableCell>
                        </TableRow>
                      )
                    })}
                  </TableBody>
                </Table>
              )}
            </CardContent>
          </Card>
          <Pager page={page} totalPages={totalPages} onMove={(p) => { setDeposits(null); setPage(p) }} />
        </>
      ) : (
        <>
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="relative w-full max-w-xs">
              {customer ? (
                <div className="flex h-8 items-center justify-between rounded-md border border-gray-200 px-2 text-sm">
                  <span>{customer.name}</span>
                  <button type="button" className="text-xs text-blue-600 underline" onClick={() => { setCustomer(null); setRPage(0); setReceivables(null) }}>
                    전체 보기
                  </button>
                </div>
              ) : (
                <CustomerPicker
                  brandId={brandId ?? 0}
                  label="미수 고객 검색"
                  placeholder="고객으로 좁히기(이름·휴대폰·상호)"
                  floating
                  onPick={(c) => { setCustomer(c); setRPage(0); setReceivables(null) }}
                />
              )}
            </div>
            <p className="text-sm">
              미수 합계 <b className="text-red-600">{receivables ? won(receivables.totalOutstanding) : '-'}</b>
              <span className="ml-1 text-xs text-gray-500">{receivables ? `${receivables.totalCount}건` : ''}</span>
            </p>
          </div>
          <Card>
            <CardContent className="p-0">
              {receivables === null ? (
                <div className="space-y-2 p-4">{[0, 1, 2].map((i) => <Skeleton key={i} className="h-8 w-full" />)}</div>
              ) : receivables.items.length === 0 ? (
                <p className="py-8 text-center text-sm text-gray-500">미수 주문이 없습니다.</p>
              ) : (
                <Table>
                  <TableHeader>
                    <TableRow>
                      <TableHead>주문번호</TableHead>
                      <TableHead>접수</TableHead>
                      <TableHead>주문자</TableHead>
                      <TableHead>상태</TableHead>
                      <TableHead className="text-right">매출</TableHead>
                      <TableHead className="text-right">입금</TableHead>
                      <TableHead className="text-right">미수</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {receivables.items.map((r) => (
                      <TableRow key={r.orderId}>
                        <TableCell className="whitespace-nowrap">
                          <Link className="text-blue-600 underline" href={`/orders?brandId=${brandId}&tab=ALL&keyword=${encodeURIComponent(r.orderNo)}`}>
                            {r.orderNo}
                          </Link>
                        </TableCell>
                        <TableCell className="whitespace-nowrap">{day(r.createdAt)}</TableCell>
                        <TableCell>{r.ordererName}</TableCell>
                        <TableCell className="whitespace-nowrap">
                          {CUSTOMER_ORDER_STATUS_LABEL[r.orderStatus as CustomerOrderStatus] ?? r.orderStatus}
                        </TableCell>
                        <TableCell className="whitespace-nowrap text-right">{won(r.sale)}</TableCell>
                        <TableCell className="whitespace-nowrap text-right">{won(r.allocated)}</TableCell>
                        <TableCell className="whitespace-nowrap text-right font-semibold text-red-600">{won(r.outstanding)}</TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              )}
            </CardContent>
          </Card>
          <Pager page={rPage} totalPages={rTotalPages} onMove={(p) => { setReceivables(null); setRPage(p) }} />
        </>
      )}

      {brandId !== null && (
        <DepositDetailDialog
          brandId={brandId}
          deposit={selected}
          onClose={() => setSelected(null)}
          onChanged={(d) => { setSelected(d); refresh() }}
        />
      )}
    </div>
  )
}
