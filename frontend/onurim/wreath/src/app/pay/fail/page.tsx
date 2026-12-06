'use client'

import { Suspense } from 'react'
import Link from 'next/link'
import { useSearchParams } from 'next/navigation'

export default function PayFailPage() {
  return (
    <Suspense>
      <PayFail />
    </Suspense>
  )
}

/** 토스 결제 실패·취소로 돌아온 화면. 돈은 나가지 않았고, 결제 기한 안이면 같은 주문으로 다시 결제할 수 있다 */
function PayFail() {
  const params = useSearchParams()
  const orderNo = params.get('orderId') ?? ''
  const canceled = params.get('code') === 'PAY_PROCESS_CANCELED'
  const message = canceled ? '결제를 취소했어요.' : (params.get('message') ?? '결제하지 못했어요.')

  return (
    <main className="flex flex-1 flex-col items-center justify-center gap-3 px-5 py-20 text-center">
      <p className="text-base font-semibold text-gray-900">{message}</p>
      <p className="text-sm text-gray-500">결제가 되지 않았어요. 결제 기한 안에는 같은 주문으로 다시 결제할 수 있어요.</p>
      {orderNo && (
        <Link
          href={`/pay/${encodeURIComponent(orderNo)}`}
          className="mt-2 rounded-xl bg-brand-600 px-6 py-3 text-sm font-semibold text-white"
        >
          다시 결제하기
        </Link>
      )}
      <Link href="/lookup" className="text-sm text-gray-500 underline">
        주문 조회
      </Link>
    </main>
  )
}
