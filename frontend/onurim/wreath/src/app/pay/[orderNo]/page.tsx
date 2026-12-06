'use client'

import { use, useEffect, useRef, useState } from 'react'
import Link from 'next/link'
import { Loader2 } from 'lucide-react'
import { ANONYMOUS, loadTossPayments, type TossPaymentsWidgets } from '@tosspayments/tosspayments-sdk'
import { BottomBar } from '@/components/BottomBar'
import { StepHeader } from '@/components/Header'
import { fetchPaymentClientKey } from '@/lib/api/wreathApi'
import { useHydrated, useOrders } from '@/lib/draft/draftStore'
import { formatPrice } from '@/lib/format'
import type { Order } from '@/types/wreath'

/**
 * 결제(토스 결제위젯). 주문서 저장 직후 오는 화면. 결제수단을 고르고 [결제하기] → 토스 인증 → /pay/success 에서 서버 승인.
 * 주문 정보는 이 탭의 주문 사본에서 읽는다(금액은 서버가 승인 때 다시 확인).
 */
export default function PayPage({ params }: { params: Promise<{ orderNo: string }> }) {
  const { orderNo } = use(params)
  const hydrated = useHydrated()
  const order = useOrders().find((o) => o.orderNo === orderNo)

  if (!hydrated) return <Loading />
  if (!order) {
    return (
      <Notice>
        이 화면에서는 주문을 찾지 못했어요.
        <br />
        주문번호와 휴대폰 번호로 주문 조회에서 확인해 주세요.
      </Notice>
    )
  }
  if (order.status !== 'PAYMENT_PENDING') {
    return <Notice done={order.orderNo}>이미 결제가 끝났거나 결제할 수 없는 주문이에요.</Notice>
  }
  return <PayForm order={order} />
}

function PayForm({ order }: { order: Order }) {
  const widgetsRef = useRef<TossPaymentsWidgets | null>(null)
  const [state, setState] = useState<'loading' | 'ready' | 'unavailable'>('loading')
  const [paying, setPaying] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const remaining = useRemaining(order.expiresAt)
  const expired = remaining !== null && remaining <= 0

  useEffect(() => {
    let cancelled = false
    ;(async () => {
      const clientKey = await fetchPaymentClientKey()
      if (!clientKey) {
        if (!cancelled) setState('unavailable')
        return
      }
      try {
        const toss = await loadTossPayments(clientKey)
        const widgets = toss.widgets({ customerKey: ANONYMOUS })
        await widgets.setAmount({ currency: 'KRW', value: order.amount })
        await Promise.all([
          widgets.renderPaymentMethods({ selector: '#payment-method', variantKey: 'DEFAULT' }),
          widgets.renderAgreement({ selector: '#payment-agreement', variantKey: 'AGREEMENT' }),
        ])
        if (cancelled) return
        widgetsRef.current = widgets
        setState('ready')
      } catch {
        if (!cancelled) setState('unavailable')
      }
    })()
    return () => {
      cancelled = true
    }
  }, [order.amount])

  async function pay() {
    const widgets = widgetsRef.current
    if (!widgets || paying || expired) return
    setPaying(true)
    setError(null)
    try {
      await widgets.requestPayment({
        orderId: order.orderNo,
        orderName: order.productName.slice(0, 100),
        customerName: order.form.senderName,
        customerMobilePhone: order.form.senderPhone.replace(/\D/g, ''),
        successUrl: `${window.location.origin}/pay/success`,
        failUrl: `${window.location.origin}/pay/fail`,
      })
    } catch (e) {
      // 결제창을 닫았거나 필수 약관·결제수단을 고르지 않은 경우(토스가 안내 문구를 준다)
      const message = e instanceof Error && e.message ? e.message : '결제를 시작하지 못했어요. 다시 시도해 주세요.'
      setError(message)
      setPaying(false)
    }
  }

  return (
    <>
      <StepHeader title="결제" backHref={`/done/${order.orderNo}`} />
      <main className="flex-1 space-y-4 px-5 py-6 lg:mx-auto lg:w-full lg:max-w-xl lg:py-10">
        <section className="rounded-2xl bg-gray-50 p-4 text-sm lg:p-5 lg:text-base">
          <p className="font-semibold text-gray-900">{order.productName}</p>
          <p className="mt-1 text-gray-600">
            {order.vendorName} · 받는 분 {order.form.receiverName}
          </p>
          <p className="mt-3 flex items-baseline justify-between">
            <span className="text-gray-600">결제 금액</span>
            <span className="text-lg font-bold text-gray-900">{formatPrice(order.amount)}</span>
          </p>
          {remaining !== null && (
            <p className={`mt-1 text-xs ${expired ? 'text-red-600' : 'text-gray-500'}`}>
              {expired ? '결제 기한이 지났어요. 주문을 다시 해 주세요.' : `${formatRemaining(remaining)} 안에 결제해 주세요.`}
            </p>
          )}
        </section>

        {state === 'loading' && <Loading />}
        {state === 'unavailable' && (
          <p className="rounded-2xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-800">
            지금은 결제를 준비하고 있어요. 잠시 후 다시 시도해 주세요. 주문은 결제 기한까지 저장돼 있어요.
          </p>
        )}
        {/* 토스 결제위젯이 그려지는 자리. 로딩 중에도 자리는 있어야 한다 */}
        <div className={state === 'unavailable' ? 'hidden' : ''}>
          <div id="payment-method" />
          <div id="payment-agreement" />
        </div>
        {error && (
          <p role="alert" className="text-sm text-red-600">
            {error}
          </p>
        )}
      </main>
      <BottomBar>
        <button
          type="button"
          onClick={() => void pay()}
          disabled={state !== 'ready' || paying || expired}
          className="flex w-full items-center justify-center gap-2 rounded-xl bg-brand-600 py-3.5 text-base font-semibold text-white disabled:bg-gray-300"
        >
          {paying && <Loader2 className="size-5 animate-spin" aria-hidden />}
          {formatPrice(order.amount)} 결제하기
        </button>
      </BottomBar>
    </>
  )
}

/** 결제 기한까지 남은 초. 기한을 모르면 null */
function useRemaining(expiresAt: string | undefined): number | null {
  const [now, setNow] = useState(() => Date.now())
  useEffect(() => {
    if (!expiresAt) return
    const timer = setInterval(() => setNow(Date.now()), 1000)
    return () => clearInterval(timer)
  }, [expiresAt])
  if (!expiresAt) return null
  return Math.floor((new Date(expiresAt).getTime() - now) / 1000)
}

function formatRemaining(seconds: number): string {
  const m = Math.floor(seconds / 60)
  const s = seconds % 60
  return m > 0 ? `${m}분 ${s}초` : `${s}초`
}

function Loading() {
  return (
    <div className="flex flex-1 items-center justify-center py-16 text-gray-400">
      <Loader2 className="size-6 animate-spin" aria-label="불러오는 중" />
    </div>
  )
}

function Notice({ children, done }: { children: React.ReactNode; done?: string }) {
  return (
    <main className="flex flex-1 flex-col items-center justify-center gap-3 px-5 py-20 text-center">
      <p className="text-sm text-gray-600">{children}</p>
      <Link
        href={done ? `/done/${done}` : '/lookup'}
        className="text-sm font-semibold text-brand-700"
      >
        {done ? '주문 확인하기' : '주문 조회하기'}
      </Link>
    </main>
  )
}
