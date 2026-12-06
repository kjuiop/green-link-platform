'use client'

import { Suspense, useState } from 'react'
import { useSearchParams } from 'next/navigation'
import { Loader2, SearchX } from 'lucide-react'
import { StepHeader } from '@/components/Header'
import { Field, inputClass } from '@/components/Field'
import { MyOrderList } from '@/components/MyOrderList'
import { OrderSummary } from '@/components/OrderSummary'
import { lookupOrder } from '@/lib/api/wreathApi'
import { useMyOrders } from '@/lib/auth/myOrders'
import { rememberOrder } from '@/lib/orderProgress'
import { formatPhoneInput, isValidPhone } from '@/lib/format'
import type { Order } from '@/types/wreath'

type Result =
  | { status: 'idle' }
  | { status: 'loading' }
  | { status: 'error' }
  | { status: 'notFound' }
  | { status: 'found'; order: Order }

export default function LookupPage() {
  return (
    <Suspense>
      <LookupView />
    </Suspense>
  )
}

/** 주문 완료 화면에서 넘어오면 주문번호를 미리 채운다(?orderNo=) */
function LookupView() {
  const initialOrderNo = (useSearchParams().get('orderNo') ?? '').slice(0, 30)
  const myOrderCount = useMyOrders().length
  const [orderNo, setOrderNo] = useState(initialOrderNo)
  const [phone, setPhone] = useState('')
  const [result, setResult] = useState<Result>({ status: 'idle' })

  const canSubmit = orderNo.trim().length > 0 && isValidPhone(phone) && result.status !== 'loading'

  async function submit() {
    if (!canSubmit) return
    setResult({ status: 'loading' })
    try {
      const order = await lookupOrder(orderNo, phone)
      if (order) rememberOrder(order.orderNo, phone, order)
      setResult(order ? { status: 'found', order } : { status: 'notFound' })
    } catch {
      setResult({ status: 'error' })
    }
  }

  return (
    <>
      <StepHeader title="주문 조회" backHref="/" />
      <main className="flex-1 space-y-5 px-5 py-6 lg:space-y-6 lg:py-8">
        <MyOrderList fresh={result.status === 'found' ? result.order : null} />
        <p className="text-sm text-gray-500 lg:text-base">
          {myOrderCount > 0 ? '다른 주문은 ' : ''}주문할 때 입력한 휴대폰 번호와 주문번호로 확인할 수 있어요.
        </p>
        <Field label="주문번호">
          <input
            value={orderNo}
            onChange={(e) => setOrderNo(e.target.value)}
            placeholder="예) S-20261204-ABC234"
            autoCapitalize="characters"
            className={inputClass}
          />
        </Field>
        <Field label="주문자 휴대폰">
          <input
            value={phone}
            onChange={(e) => setPhone(formatPhoneInput(e.target.value))}
            inputMode="numeric"
            placeholder="010-0000-0000"
            className={inputClass}
          />
        </Field>
        <button
          type="button"
          onClick={submit}
          disabled={!canSubmit}
          className="flex w-full items-center justify-center gap-2 rounded-xl bg-brand-600 py-3.5 text-base font-semibold text-white disabled:bg-gray-300"
        >
          {result.status === 'loading' && <Loader2 className="size-5 animate-spin" aria-hidden />}
          조회하기
        </button>

        {result.status === 'error' && (
          <p role="alert" className="py-4 text-center text-sm text-red-600">
            조회하지 못했어요. 잠시 후 다시 시도해 주세요.
          </p>
        )}
        {result.status === 'notFound' && (
          <div role="alert" className="flex flex-col items-center gap-2 py-6 text-center text-gray-500">
            <SearchX className="size-8" aria-hidden />
            <p className="text-sm">일치하는 주문이 없어요. 주문번호와 휴대폰 번호를 다시 확인해 주세요.</p>
          </div>
        )}
        {result.status === 'found' && <OrderSummary order={result.order} />}
      </main>
    </>
  )
}
