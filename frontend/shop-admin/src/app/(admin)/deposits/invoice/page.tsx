'use client'

import Link from 'next/link'
import { useSearchParams } from 'next/navigation'
import { Suspense, useEffect, useMemo, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { day, errorMessage, today, won } from '@/components/deposits/depositFormat'
import { downloadInvoiceExcel, fetchInvoice } from '@/lib/api/invoiceApi'
import { fetchStatements } from '@/lib/api/statementApi'
import { MonthlyStatements } from '@/components/deposits/MonthlyStatements'
import type { StatementList } from '@/types/statement'
import { formatPhone } from '@/lib/phone'
import { PAYMENT_TERMS_LABEL, type PaymentTerms } from '@/types/order'
import type { Invoice } from '@/types/invoice'

function thisMonth(): string {
  return today().slice(0, 7)
}

function bizNo(v: string | null) {
  return v && v.length === 10 ? `${v.slice(0, 3)}-${v.slice(3, 5)}-${v.slice(5)}` : v
}

function join(...parts: (string | null | undefined)[]) {
  return parts.filter((p) => p && p.trim()).join(' · ')
}

/**
 * 월말 청구서(#1121, T-024). 그 달에 처음 매출이 잡힌 주문을 고르고(기본 전체) 인쇄·PDF(브라우저)·엑셀로 낸다.
 * 금액은 장부 매출·입금 배분 그대로 — 선택 주문 합계 − 입금 = 미수.
 */
export default function InvoicePage() {
  return (
    <Suspense>
      <InvoiceContent />
    </Suspense>
  )
}

function InvoiceContent() {
  const params = useSearchParams()
  const brandId = Number(params.get('brandId')) || null
  const customerId = Number(params.get('customerId')) || null
  // 형식이 틀린 month(예: 2026-1)는 이번 달로 — 조회를 건너뛰어 스켈레톤만 도는 일이 없게
  const [month, setMonth] = useState(() => {
    const m = params.get('month')
    return m && /^\d{4}-\d{2}$/.test(m) ? m : thisMonth()
  })
  const [state, setState] = useState<{ key: string; data: Invoice | null; error: string } | null>(null)
  const [unchecked, setUnchecked] = useState<Set<number>>(new Set())
  const [downloading, setDownloading] = useState(false)
  const [downloadError, setDownloadError] = useState('')
  const key = `${brandId}-${customerId}-${month}`
  // 월말 거래명세표(#1201) — 같은 고객·월
  const [stmts, setStmts] = useState<{ key: string; data: StatementList | null; error: string } | null>(null)

  useEffect(() => {
    if (brandId === null || customerId === null) return
    let cancelled = false
    fetchInvoice(brandId, customerId, month)
      .then((d) => { if (!cancelled) { setState({ key, data: d, error: '' }); setUnchecked(new Set()) } })
      .catch((e) => { if (!cancelled) setState({ key, data: null, error: errorMessage(e, '청구서를 불러오지 못했습니다.') }) })
    return () => { cancelled = true }
  }, [brandId, customerId, month, key])

  useEffect(() => {
    if (brandId === null || customerId === null) return
    let cancelled = false
    fetchStatements(brandId, customerId, month)
      .then((d) => { if (!cancelled) setStmts({ key, data: d, error: '' }) })
      .catch((e) => { if (!cancelled) setStmts({ key, data: null, error: errorMessage(e, '거래명세표를 불러오지 못했습니다.') }) })
    return () => { cancelled = true }
  }, [brandId, customerId, month, key])

  const inv = state?.key === key ? state.data : null
  const error = state?.key === key ? state.error : ''
  const selected = useMemo(() => (inv ? inv.orders.filter((o) => !unchecked.has(o.orderId)) : []), [inv, unchecked])
  const statementList = stmts?.key === key ? stmts.data : null
  const locked = statementList?.lockedOrders ?? {}
  const candidates = selected.filter((o) => !locked[String(o.orderId)])
    .map((o) => ({ orderId: o.orderId, orderNo: o.orderNo, sale: o.sale }))
  const totals = useMemo(() => ({
    sale: selected.reduce((n, o) => n + o.sale, 0),
    allocated: selected.reduce((n, o) => n + o.allocated, 0),
    outstanding: selected.reduce((n, o) => n + o.outstanding, 0),
  }), [selected])

  if (brandId === null || customerId === null) {
    return <p className="text-sm text-gray-500">고객 거래 장부의 [월말 청구서]에서 열어 주세요.</p>
  }

  function toggle(id: number) {
    setUnchecked((prev) => {
      const next = new Set(prev)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })
  }

  async function excel() {
    if (!inv || brandId === null || customerId === null) return
    setDownloading(true)
    setDownloadError('')
    try {
      await downloadInvoiceExcel(brandId, customerId, month, selected.map((o) => o.orderId))
    } catch (e) {
      setDownloadError(errorMessage(e, '엑셀을 내려받지 못했습니다.'))
    } finally {
      setDownloading(false)
    }
  }

  const [y, m] = month.split('-')
  const s = inv?.supplier
  const c = inv?.customer

  return (
    <div className="mx-auto max-w-4xl space-y-4">
      <div className="print-hide flex flex-wrap items-center gap-2">
        <Link className="text-sm text-blue-600 underline" href={`/customers?brandId=${brandId}&customerId=${customerId}`}>← 고객</Link>
        <h1 className="mr-auto text-xl font-semibold">월말 청구서</h1>
        <input
          type="month"
          aria-label="청구 월"
          className="h-9 rounded-md border border-gray-200 bg-white px-2 text-sm"
          value={month}
          max={thisMonth()}
          onChange={(e) => e.target.value && setMonth(e.target.value)}
        />
        <Button size="sm" variant="outline" disabled={!inv || selected.length === 0} onClick={() => window.print()}>
          인쇄 / PDF 저장
        </Button>
        <Button size="sm" disabled={!inv || selected.length === 0 || downloading} onClick={() => void excel()}>
          {downloading ? '내려받는 중…' : '엑셀'}
        </Button>
      </div>
      {downloadError && <p className="print-hide text-xs text-red-600">{downloadError}</p>}
      {error && <p className="print-hide text-sm text-red-600">{error}</p>}
      {s?.empty && (
        <p className="print-hide rounded-md border border-amber-200 bg-amber-50 p-3 text-xs text-amber-800">
          사업체 정보(상호·사업자번호 등)가 비어 있어요. 브랜드 관리 → [사업체 정보]에서 입력하면 공급자 칸에 찍혀요.
        </p>
      )}

      {inv && (
        <MonthlyStatements brandId={brandId} customerId={customerId} month={month} data={statementList}
          loadError={stmts?.key === key ? stmts.error : ''} candidates={candidates}
          lockedSelected={selected.length - candidates.length}
          onChanged={(next) => setStmts({ key, data: next, error: '' })} />
      )}

      {!inv && !error && <div className="space-y-2">{[0, 1, 2].map((i) => <Skeleton key={i} className="h-10 w-full" />)}</div>}

      {inv && s && c && (
        <div className="space-y-4 rounded-lg border border-gray-200 bg-white p-6 text-sm print:border-0 print:p-0">
          <div className="text-center">
            <h2 className="text-2xl font-bold tracking-widest">청 구 서</h2>
            <p className="mt-1 text-xs text-gray-500">(거래명세서) · {y}년 {Number(m)}월분 · 발행일 {day(today())}</p>
          </div>

          <div className="grid grid-cols-2 gap-3 text-xs">
            <table className="w-full border border-gray-300">
              <caption className="border border-b-0 border-gray-300 bg-gray-50 py-1 font-semibold">공급자</caption>
              <tbody>
                <InfoRow label="상호" value={s.businessName ?? s.brandName} />
                <InfoRow label="대표자" value={s.ownerName} />
                <InfoRow label="사업자번호" value={bizNo(s.bizNo)} />
                <InfoRow label="주소" value={s.address} />
                <InfoRow label="전화" value={s.phone ? formatPhone(s.phone) : null} />
              </tbody>
            </table>
            <table className="w-full border border-gray-300">
              <caption className="border border-b-0 border-gray-300 bg-gray-50 py-1 font-semibold">공급받는 자</caption>
              <tbody>
                <InfoRow label="상호" value={c.companyName ?? c.name} />
                <InfoRow label="담당자" value={c.contactName ?? c.name} />
                <InfoRow label="사업자번호" value={bizNo(c.bizNo)} />
                <InfoRow label="주소" value={c.address} />
                <InfoRow label="업태·종목" value={[c.bizType, c.bizItem].filter(Boolean).join(' / ') || null} />
                <InfoRow label="연락처" value={c.phone ? formatPhone(c.phone) : null} />
                <InfoRow label="결제조건" value={c.paymentTerms ? PAYMENT_TERMS_LABEL[c.paymentTerms as PaymentTerms] ?? c.paymentTerms : null} />
              </tbody>
            </table>
          </div>

          <div className="flex items-baseline justify-between rounded-md bg-gray-50 px-3 py-2 print:border print:border-gray-300">
            <span className="font-semibold">청구 금액(미수)</span>
            <span className="text-lg font-bold">{won(totals.outstanding)}</span>
          </div>

          {inv.orders.length === 0 ? (
            <p className="py-6 text-center text-gray-500">{y}년 {Number(m)}월에 매출이 잡힌 주문이 없어요.</p>
          ) : (
            <table className="w-full border-collapse text-xs">
              <thead>
                <tr className="border-y border-gray-400 bg-gray-50">
                  <th className="print-hide w-8 py-1.5" />
                  <th className="px-1 py-1.5 text-left">일자</th>
                  <th className="px-1 py-1.5 text-left">주문번호 · 장소</th>
                  <th className="px-1 py-1.5 text-left">상품</th>
                  <th className="px-1 py-1.5 text-right">수량</th>
                  <th className="px-1 py-1.5 text-right">단가</th>
                  <th className="px-1 py-1.5 text-right">금액</th>
                </tr>
              </thead>
              {inv.orders.map((o) => {
                const off = unchecked.has(o.orderId)
                return (
                  <tbody key={o.orderId} className={`border-b border-gray-200 ${off ? 'text-gray-300 print:hidden' : ''}`}>
                    {o.items.map((it, i) => (
                      <tr key={i}>
                        {i === 0 && (
                          <td rowSpan={o.items.length + (o.adjustmentAmount !== 0 ? 2 : 1)} className="print-hide py-1 text-center align-top">
                            <input type="checkbox" aria-label={`${o.orderNo} 포함`} checked={!off} onChange={() => toggle(o.orderId)} />
                            {locked[String(o.orderId)] && (
                              <span className="mt-0.5 block text-[10px] leading-tight text-green-700"
                                title={`거래명세표 ${locked[String(o.orderId)]}`} aria-label={`거래명세표 ${locked[String(o.orderId)]}에 포함`}>
                                명세표
                              </span>
                            )}
                          </td>
                        )}
                        <td className="px-1 py-1 align-top whitespace-nowrap">{i === 0 ? day(o.bookedOn) : ''}</td>
                        <td className="px-1 py-1 align-top">{i === 0 ? join(o.orderNo, o.placeName, o.receiverName) : ''}</td>
                        <td className="px-1 py-1">{join(it.name, it.spec)}</td>
                        <td className="px-1 py-1 text-right">{it.quantity}</td>
                        <td className="px-1 py-1 text-right">{won(it.unitPrice)}</td>
                        <td className="px-1 py-1 text-right">{won(it.lineAmount)}</td>
                      </tr>
                    ))}
                    {o.adjustmentAmount !== 0 && (
                      <tr>
                        <td colSpan={2} />
                        <td className="px-1 py-1 text-gray-600" colSpan={3}>조정{o.adjustmentReason ? ` · ${o.adjustmentReason}` : ''}</td>
                        <td className="px-1 py-1 text-right">{won(o.adjustmentAmount)}</td>
                      </tr>
                    )}
                    <tr className="text-gray-600">
                      <td colSpan={2} />
                      <td className="px-1 py-1 text-right" colSpan={4}>
                        주문 합계 <b className={off ? '' : 'text-gray-900'}>{won(o.sale)}</b>
                        {o.allocated > 0 && <> · 입금 {won(o.allocated)}</>} · 미수 <b className={off ? '' : 'text-gray-900'}>{won(o.outstanding)}</b>
                      </td>
                    </tr>
                  </tbody>
                )
              })}
            </table>
          )}

          <table className="ml-auto w-64 text-sm">
            <tbody>
              <tr><td className="py-0.5 text-gray-600">합계({selected.length}건)</td><td className="text-right">{won(totals.sale)}</td></tr>
              <tr><td className="py-0.5 text-gray-600">입금</td><td className="text-right">{totals.allocated > 0 ? `−${won(totals.allocated)}` : won(0)}</td></tr>
              <tr className="border-t border-gray-400 font-bold"><td className="py-1">청구 금액(미수)</td><td className="text-right">{won(totals.outstanding)}</td></tr>
            </tbody>
          </table>

          {s.bankAccount && (
            <p className="text-xs">입금 계좌: <b>{join(s.bankName, s.bankAccount, s.accountHolder ? `예금주 ${s.accountHolder}` : null)}</b></p>
          )}
        </div>
      )}
    </div>
  )
}

function InfoRow({ label, value }: { label: string; value: string | null | undefined }) {
  return (
    <tr className="border-t border-gray-300">
      <th className="w-20 bg-gray-50 px-2 py-1 text-left font-normal text-gray-600">{label}</th>
      <td className="px-2 py-1">{value ?? ''}</td>
    </tr>
  )
}
