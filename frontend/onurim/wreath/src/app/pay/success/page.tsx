'use client'

import { Suspense, useEffect, useRef, useState } from 'react'
import Link from 'next/link'
import { useRouter, useSearchParams } from 'next/navigation'
import { Loader2 } from 'lucide-react'
import { ApiError, confirmPayment } from '@/lib/api/wreathApi'

export default function PaySuccessPage() {
  return (
    <Suspense>
      <PaySuccess />
    </Suspense>
  )
}

/** 토스 인증이 끝나 돌아온 화면. 서버에 승인을 요청하고(여기서 실제 결제), 성공하면 완료 화면으로 */
function PaySuccess() {
  const router = useRouter()
  const params = useSearchParams()
  const orderNo = params.get('orderId') ?? ''
  const paymentKey = params.get('paymentKey') ?? ''
  const amount = Number(params.get('amount'))
  const valid = orderNo !== '' && paymentKey !== '' && Number.isFinite(amount)
  const [failure, setFailure] = useState<string | null>(null)
  const error = valid ? failure : '결제 정보가 올바르지 않아요. 다시 결제해 주세요.'
  const started = useRef(false)

  useEffect(() => {
    // 개발 모드 이중 실행·새로고침에도 승인 요청은 한 번만(서버도 같은 결제는 한 번만 처리)
    if (started.current || !valid) return
    started.current = true
    confirmPayment(orderNo, paymentKey, amount)
      .then(() => router.replace(`/done/${encodeURIComponent(orderNo)}`))
      .catch((e) => setFailure(e instanceof ApiError ? e.message : '결제를 승인하지 못했어요. 잠시 후 다시 시도해 주세요.'))
  }, [valid, orderNo, paymentKey, amount, router])

  if (!error) {
    return (
      <main className="flex flex-1 flex-col items-center justify-center gap-3 px-5 py-20 text-center text-gray-600">
        <Loader2 className="size-7 animate-spin text-brand-600" aria-hidden />
        <p className="text-sm">결제를 확인하고 있어요. 창을 닫지 말아 주세요.</p>
      </main>
    )
  }
  return (
    <main className="flex flex-1 flex-col items-center justify-center gap-3 px-5 py-20 text-center">
      <p role="alert" className="text-sm text-red-600">{error}</p>
      {orderNo && (
        <Link href={`/pay/${encodeURIComponent(orderNo)}`} className="text-sm font-semibold text-brand-700">
          다시 결제하기
        </Link>
      )}
      <Link href="/lookup" className="text-sm text-gray-500 underline">
        주문 조회
      </Link>
    </main>
  )
}
