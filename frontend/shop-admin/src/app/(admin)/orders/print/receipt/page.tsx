'use client'

import Link from 'next/link'
import { useSearchParams } from 'next/navigation'
import { Suspense, useEffect, useState } from 'react'
import { usePrintFlow } from '@/components/orders/usePrintFlow'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { errorMessage, won } from '@/components/deposits/depositFormat'
import { fetchBusinessInfo } from '@/lib/api/invoiceApi'
import { fetchOrder } from '@/lib/api/orderApi'
import { formatPhone } from '@/lib/phone'
import type { BusinessInfo } from '@/types/invoice'
import { formatDelivery, type AdminOrderDetail } from '@/types/order'
import { deliveryPlace } from '@/lib/deliveryPlace'

const EVENT_LABEL: Record<string, string> = { FUNERAL: '장례식', WEDDING: '결혼식', OTHER: '기타' }

/** 주문 수정과 같은 규칙(서버 ShopOrder.isRevisable): 온우림 발주 전 + 접수·보류 */
function revisable(o: AdminOrderDetail) {
  return o.status === 'NOT_DISPATCHED' && (o.orderStatus === 'RECEIVED' || o.orderStatus === 'ON_HOLD')
}

/**
 * 인수증 출력(#1125). 금액은 기본으로 숨긴다(명세 8.1). 문구를 고치면 기본은 이번 출력에만(T-027),
 * 인쇄 창이 닫히면 실제로 인쇄됐는지 묻는다 — 브라우저는 완료를 알려 주지 않는다(T-034).
 */
export default function ReceiptPrintPage() {
  return (
    <Suspense>
      <ReceiptContent />
    </Suspense>
  )
}

function ReceiptContent() {
  const params = useSearchParams()
  const brandId = Number(params.get('brandId')) || null
  const orderId = Number(params.get('orderId')) || null

  const [order, setOrder] = useState<AdminOrderDetail | null>(null)
  const [biz, setBiz] = useState<BusinessInfo | null>(null)
  const [loadError, setLoadError] = useState('')
  const [left, setLeft] = useState('')
  const [right, setRight] = useState('')
  const [card, setCard] = useState('')
  const [showAmount, setShowAmount] = useState(false)
  const [apply, setApply] = useState(false)
  const flow = usePrintFlow(brandId, orderId, 'DELIVERY_RECEIPT')

  useEffect(() => {
    if (brandId === null || orderId === null) return
    let cancelled = false
    fetchOrder(brandId, orderId)
      .then((detail) => {
        if (cancelled) return
        setOrder(detail)
        setLeft(detail.ribbonLeft ?? '')
        setRight(detail.ribbonRight ?? '')
        setCard(detail.intake.cardMessage ?? '')
      })
      .catch((e) => { if (!cancelled) setLoadError(errorMessage(e, '주문을 불러오지 못했습니다.')) })
    // 사업체 정보는 권한(브랜드 관리 메뉴)이 없을 수 있다 — 없으면 브랜드 이름 없이 출력
    fetchBusinessInfo(brandId).then((b) => { if (!cancelled) setBiz(b) }).catch(() => {})
    return () => { cancelled = true }
  }, [brandId, orderId])

  if (brandId === null || orderId === null) {
    return <p className="text-sm text-gray-500">주문 상세의 [인수증 출력]에서 열어 주세요.</p>
  }
  if (loadError) return <p className="text-sm text-red-600">{loadError}</p>
  if (!order) return <Skeleton className="h-96 w-full" />

  const canApply = revisable(order)
  const changed = left !== (order.ribbonLeft ?? '') || right !== (order.ribbonRight ?? '') || card !== (order.intake.cardMessage ?? '')

  function print() {
    if (!order) return
    flow.print({
      showAmount, ribbonLeft: left, ribbonRight: right, cardMessage: card,
      applyToOrder: canApply && apply && changed, expectedVersion: order.version,
    }, (r) => {
      if (r.print.appliedToOrder) setOrder({ ...order, ribbonLeft: r.print.ribbonLeft, ribbonRight: r.print.ribbonRight,
        intake: { ...order.intake, cardMessage: r.print.cardMessage }, version: r.orderVersion })
    })
  }

  const productTotal = order.items.reduce((n, it) => n + it.lineAmount, 0)
  const brandTitle = biz?.businessName ?? null

  return (
    <div className="mx-auto max-w-3xl">
      <div className="print-hide mb-4 space-y-3 rounded-md border border-gray-200 bg-white p-4 text-sm">
        <div className="flex items-center justify-between">
          <p className="font-medium">인수증 출력 · {order.orderNo}</p>
          <Link href={`/orders?brandId=${brandId}&keyword=${encodeURIComponent(order.orderNo)}`} className="text-xs text-gray-500 underline">주문으로</Link>
        </div>
        <div className="grid gap-2 sm:grid-cols-2">
          <label className="block">
            <span className="text-xs text-gray-500">리본 왼쪽(보내는 분)</span>
            <input value={left} onChange={(e) => setLeft(e.target.value)} maxLength={100}
              className="mt-1 w-full rounded-md border border-gray-200 px-2 py-1" />
          </label>
          <label className="block">
            <span className="text-xs text-gray-500">리본 오른쪽(문구)</span>
            <input value={right} onChange={(e) => setRight(e.target.value)} maxLength={100}
              className="mt-1 w-full rounded-md border border-gray-200 px-2 py-1" />
          </label>
        </div>
        <label className="block">
          <span className="text-xs text-gray-500">카드 문구</span>
          <textarea value={card} onChange={(e) => setCard(e.target.value)} maxLength={500} rows={2}
            className="mt-1 w-full rounded-md border border-gray-200 px-2 py-1" />
        </label>
        <div className="flex flex-wrap items-center gap-4">
          <label className="flex items-center gap-1">
            <input type="checkbox" checked={showAmount} onChange={(e) => setShowAmount(e.target.checked)} />
            금액 표시
          </label>
          <label className={`flex items-center gap-1 ${canApply ? '' : 'text-gray-400'}`}>
            <input type="checkbox" checked={canApply && apply} disabled={!canApply} onChange={(e) => setApply(e.target.checked)} />
            원본 주문에도 반영
          </label>
          {!canApply && <span className="text-xs text-gray-500">발주했거나 완료·취소된 주문은 이번 출력에만 적용돼요</span>}
          {canApply && changed && !apply && <span className="text-xs text-gray-500">고친 문구는 이번 출력에만 적용돼요</span>}
        </div>
        {flow.reasonInput}
        {flow.error && <p className="text-xs text-red-600">{flow.error}</p>}
        <Button type="button" onClick={print} disabled={flow.busy}>{flow.busy ? '기록 중…' : '인쇄'}</Button>
      </div>

      <article className="bg-white p-8 text-sm text-gray-900 print:p-0">
        <h1 className="text-center text-2xl font-bold tracking-widest">인 수 증</h1>
        <p className="mt-1 text-center text-xs text-gray-500">
          {[brandTitle, biz?.phone ? formatPhone(biz.phone) : null].filter(Boolean).join(' · ')}
        </p>

        <table className="mt-6 w-full border-collapse text-sm">
          <tbody>
            <Row label="주문번호" value={order.orderNo} />
            <Row label="배송일시" value={formatDelivery(order.deliveryAt, order.intake.deliveryTimeType, order.intake.deliveryTimeCustom)} />
            <Row label="행사" value={order.eventKind ? EVENT_LABEL[order.eventKind] : null} />
            <Row label="배송지" value={[deliveryPlace(order.placeName, order.deliveryAddress), order.deliveryAddressDetail].filter(Boolean).join(' ') || null} />
            <Row label="받는 분" value={[order.receiverName, order.receiverPhone ? formatPhone(order.receiverPhone) : null].filter(Boolean).join(' · ')} />
          </tbody>
        </table>

        <table className="mt-4 w-full border-collapse text-sm">
          <thead>
            <tr className="border-y border-gray-400 bg-gray-50">
              <th className="px-2 py-1 text-left">상품</th>
              <th className="px-2 py-1 text-left">규격</th>
              <th className="px-2 py-1 text-right">수량</th>
              {showAmount && <th className="px-2 py-1 text-right">단가</th>}
              {showAmount && <th className="px-2 py-1 text-right">금액</th>}
            </tr>
          </thead>
          <tbody>
            {order.items.map((it) => (
              <tr key={it.id} className="border-b border-gray-200">
                <td className="px-2 py-1">{it.name}</td>
                <td className="px-2 py-1">{it.spec ?? ''}</td>
                <td className="px-2 py-1 text-right">{it.quantity}</td>
                {showAmount && <td className="px-2 py-1 text-right">{won(it.unitPrice)}</td>}
                {showAmount && <td className="px-2 py-1 text-right">{won(it.lineAmount)}</td>}
              </tr>
            ))}
          </tbody>
          {showAmount && (
            <tfoot>
              {order.intake.adjustmentAmount !== 0 && (
                <tr><td colSpan={4} className="px-2 py-1 text-right text-gray-600">상품 {won(productTotal)} · 조정</td>
                  <td className="px-2 py-1 text-right">{won(order.intake.adjustmentAmount)}</td></tr>
              )}
              <tr className="border-t border-gray-400 font-semibold">
                <td colSpan={4} className="px-2 py-1 text-right">합계</td>
                <td className="px-2 py-1 text-right">{won(order.totalAmount)}</td>
              </tr>
            </tfoot>
          )}
        </table>

        <table className="mt-4 w-full border-collapse text-sm">
          <tbody>
            <Row label="리본(보내는 분)" value={left.trim() || null} />
            <Row label="리본(문구)" value={right.trim() || null} />
            <Row label="카드 문구" value={card.trim() || null} />
          </tbody>
        </table>

        <div className="mt-8 border-t border-gray-400 pt-4">
          <p className="font-medium">인수 확인</p>
          <p className="mt-1 text-xs text-gray-500">위 상품을 이상 없이 받았습니다.</p>
          <div className="mt-6 grid grid-cols-2 gap-6">
            <p>받은 일시 : ______________________</p>
            <p>받는 분 : ____________________ (서명)</p>
          </div>
        </div>
      </article>

      {flow.dialog}
    </div>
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
