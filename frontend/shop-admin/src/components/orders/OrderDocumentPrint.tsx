'use client'

import Link from 'next/link'
import { useSearchParams } from 'next/navigation'
import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { day, errorMessage, won } from '@/components/deposits/depositFormat'
import { usePrintFlow } from '@/components/orders/usePrintFlow'
import { fetchSimpleReceipt, fetchStatement } from '@/lib/api/documentApi'
import { formatPhone } from '@/lib/phone'
import { DEPOSIT_METHOD_LABEL } from '@/types/deposit'
import type { OrderDocument } from '@/types/document'
import { formatDelivery } from '@/types/order'

type Kind = 'statement' | 'simple-receipt'

const TITLE: Record<Kind, string> = { statement: '거래명세표', 'simple-receipt': '간이영수증' }

function bizNo(v: string | null) {
  return v && v.length === 10 ? `${v.slice(0, 3)}-${v.slice(3, 5)}-${v.slice(5)}` : v
}


/**
 * 주문 거래명세표·간이영수증 출력(#1129). 금액은 서버 값 그대로 — 거래명세표 합계 = 장부 매출, 간이영수증 = 확인된 입금만.
 * 출력 흐름(요청 기록 → 인쇄 → 인쇄됐나요?)은 인수증과 같다.
 */
export function OrderDocumentPrint({ kind }: { kind: Kind }) {
  const params = useSearchParams()
  const brandId = Number(params.get('brandId')) || null
  const orderId = Number(params.get('orderId')) || null
  const flow = usePrintFlow(brandId, orderId, kind === 'statement' ? 'TRANSACTION_STATEMENT' : 'SIMPLE_RECEIPT')
  const [state, setState] = useState<{ doc: OrderDocument | null; error: string } | null>(null)

  useEffect(() => {
    if (brandId === null || orderId === null) return
    let cancelled = false
    const load = kind === 'statement' ? fetchStatement : fetchSimpleReceipt
    load(brandId, orderId)
      .then((doc) => { if (!cancelled) setState({ doc, error: '' }) })
      .catch((e) => { if (!cancelled) setState({ doc: null, error: errorMessage(e, '문서를 불러오지 못했습니다.') }) })
    return () => { cancelled = true }
  }, [brandId, orderId, kind])

  if (brandId === null || orderId === null) {
    return <p className="text-sm text-gray-500">주문 상세의 [{TITLE[kind]}]에서 열어 주세요.</p>
  }
  const back = (orderNo?: string) => (
    <Link href={`/orders?brandId=${brandId}${orderNo ? `&keyword=${encodeURIComponent(orderNo)}` : ''}`}
      className="text-xs text-gray-500 underline">주문으로</Link>
  )
  if (state?.error) {
    return (
      <div className="mx-auto max-w-3xl space-y-2 rounded-md border border-gray-200 bg-white p-4 text-sm">
        <p className="text-red-600">{state.error}</p>
        {back()}
      </div>
    )
  }
  const doc = state?.doc
  if (!doc) return <Skeleton className="h-96 w-full" />

  const productTotal = doc.items.reduce((n, it) => n + it.lineAmount, 0)

  return (
    <div className="mx-auto max-w-3xl">
      <div className="print-hide mb-4 space-y-3 rounded-md border border-gray-200 bg-white p-4 text-sm">
        <div className="flex items-center justify-between">
          <p className="font-medium">{TITLE[kind]} 출력 · {doc.orderNo}</p>
          {back(doc.orderNo)}
        </div>
        {flow.reasonInput}
        {flow.error && <p className="text-xs text-red-600">{flow.error}</p>}
        <Button type="button" onClick={() => flow.print()} disabled={flow.busy}>{flow.busy ? '기록 중…' : '인쇄'}</Button>
      </div>

      <article className="bg-white p-8 text-sm text-gray-900 print:p-0">
        <h1 className="text-center text-2xl font-bold tracking-widest">
          {kind === 'statement' ? '거 래 명 세 표' : '영 수 증 (간이)'}
        </h1>
        <p className="mt-1 text-center text-xs text-gray-500">발행일 {day(doc.issuedOn)} · 주문번호 {doc.orderNo}</p>

        <div className="mt-6 grid grid-cols-2 gap-4">
          <Party title="공급자" rows={[
            ['상호', doc.supplier.businessName ?? doc.supplier.brandName],
            ['대표자', doc.supplier.ownerName],
            ['사업자번호', bizNo(doc.supplier.bizNo)],
            ['주소', doc.supplier.address],
            ['연락처', doc.supplier.phone ? formatPhone(doc.supplier.phone) : null],
          ]} />
          <Party title={kind === 'statement' ? '공급받는자' : '받는 분'} rows={[
            ['상호·성명', doc.buyer.companyName ? `${doc.buyer.companyName} (${doc.buyer.name ?? ''})` : doc.buyer.name],
            ['사업자번호', bizNo(doc.buyer.bizNo)],
            ['연락처', doc.buyer.phone ? formatPhone(doc.buyer.phone) : null],
          ]} />
        </div>

        {kind === 'simple-receipt' && (
          <div className="mt-6 border-y-2 border-gray-800 py-3 text-center">
            <span className="text-gray-600">받은 금액</span>
            <span className="ml-3 text-2xl font-bold">{won(doc.paidTotal)}</span>
          </div>
        )}

        <table className="mt-6 w-full border-collapse text-sm">
          <tbody>
            <Row label="거래 내용" value={[doc.placeName, formatDelivery(doc.deliveryAt, doc.deliveryTimeType, doc.deliveryTimeCustom)].filter(Boolean).join(' · ') || null} />
            {doc.receiverName && <Row label="받는 분(현장)" value={doc.receiverName} />}
          </tbody>
        </table>

        <table className="mt-4 w-full border-collapse text-sm">
          <thead>
            <tr className="border-y border-gray-400 bg-gray-50">
              <th className="px-2 py-1 text-left">품명</th>
              <th className="px-2 py-1 text-left">규격</th>
              <th className="px-2 py-1 text-right">수량</th>
              <th className="px-2 py-1 text-right">단가</th>
              <th className="px-2 py-1 text-right">금액</th>
            </tr>
          </thead>
          <tbody>
            {doc.items.map((it, i) => (
              <tr key={i} className="border-b border-gray-200">
                <td className="px-2 py-1">{it.name}</td>
                <td className="px-2 py-1">{it.spec ?? ''}</td>
                <td className="px-2 py-1 text-right">{it.quantity}</td>
                <td className="px-2 py-1 text-right">{won(it.unitPrice)}</td>
                <td className="px-2 py-1 text-right">{won(it.lineAmount)}</td>
              </tr>
            ))}
          </tbody>
          <tfoot>
            {doc.adjustmentAmount !== 0 && (
              <tr><td colSpan={4} className="px-2 py-1 text-right text-gray-600">
                상품 {won(productTotal)} · 조정{doc.adjustmentReason ? `(${doc.adjustmentReason})` : ''}</td>
                <td className="px-2 py-1 text-right">{won(doc.adjustmentAmount)}</td></tr>
            )}
            <tr className="border-t border-gray-400 font-semibold">
              <td colSpan={4} className="px-2 py-1 text-right">합계{kind === 'statement' ? ' (면세)' : ''}</td>
              <td className="px-2 py-1 text-right">{won(doc.saleTotal)}</td>
            </tr>
          </tfoot>
        </table>

        {kind === 'simple-receipt' && (
          <>
            <table className="mt-6 w-full border-collapse text-sm">
              <thead>
                <tr className="border-y border-gray-400 bg-gray-50">
                  <th className="px-2 py-1 text-left">입금일</th>
                  <th className="px-2 py-1 text-left">수단</th>
                  <th className="px-2 py-1 text-right">금액</th>
                </tr>
              </thead>
              <tbody>
                {doc.payments.map((p, i) => (
                  <tr key={i} className="border-b border-gray-200">
                    <td className="px-2 py-1">{day(p.receivedOn)}</td>
                    <td className="px-2 py-1">{DEPOSIT_METHOD_LABEL[p.method] ?? p.method}</td>
                    <td className="px-2 py-1 text-right">{won(p.amount)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            <p className="mt-8 text-center text-base font-medium">위 금액을 정히 영수합니다.</p>
            <p className="mt-2 text-center">{day(doc.issuedOn)}</p>
            <p className="mt-4 text-right">공급자 {doc.supplier.businessName ?? ''} (인)</p>
            <p className="mt-8 border-t border-gray-300 pt-2 text-xs text-gray-500">
              이 영수증은 전자 증빙(세금계산서·현금영수증)이 아닙니다.
            </p>
          </>
        )}
        {kind === 'statement' && (
          <p className="mt-8 text-right">공급자 {doc.supplier.businessName ?? ''} (인)</p>
        )}
      </article>

      {flow.dialog}
    </div>
  )
}

function Party({ title, rows }: { title: string; rows: [string, string | null][] }) {
  return (
    <table className="w-full border-collapse border border-gray-300 text-xs">
      <caption className="border border-b-0 border-gray-300 bg-gray-50 py-1 font-medium">{title}</caption>
      <tbody>
        {rows.map(([label, value]) => (
          <tr key={label} className="border-b border-gray-200">
            <th className="w-20 bg-gray-50 px-2 py-1 text-left font-medium text-gray-600">{label}</th>
            <td className="px-2 py-1">{value ?? ''}</td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}

function Row({ label, value }: { label: string; value: string | null }) {
  return (
    <tr className="border-b border-gray-200">
      <th className="w-32 bg-gray-50 px-2 py-1.5 text-left font-medium text-gray-600">{label}</th>
      <td className="whitespace-pre-wrap px-2 py-1.5">{value ?? ''}</td>
    </tr>
  )
}
