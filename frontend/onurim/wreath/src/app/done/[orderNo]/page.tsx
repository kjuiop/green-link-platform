'use client'

import { use, useEffect } from 'react'
import Link from 'next/link'
import { CircleCheck, Loader2 } from 'lucide-react'
import { BottomBar } from '@/components/BottomBar'
import { OrderSummary } from '@/components/OrderSummary'
import { resetDraft, useHydrated, useOrders } from '@/lib/draft/draftStore'

export default function DonePage({ params }: { params: Promise<{ orderNo: string }> }) {
  const { orderNo } = use(params)
  const hydrated = useHydrated()
  const order = useOrders().find((o) => o.orderNo === orderNo)

  useEffect(() => {
    resetDraft()
  }, [])

  if (!hydrated) {
    return (
      <div className="flex flex-1 items-center justify-center py-20 text-gray-400">
        <Loader2 className="size-6 animate-spin" aria-label="불러오는 중" />
      </div>
    )
  }

  if (!order) {
    return (
      <main className="flex flex-1 flex-col items-center justify-center gap-3 px-5 py-20 text-center">
        <p className="text-sm text-gray-600">주문 내역을 찾을 수 없어요.</p>
        <Link href="/lookup" className="text-sm font-semibold text-brand-700">
          주문 조회하기
        </Link>
      </main>
    )
  }

  return (
    <>
      <main className="flex-1 space-y-5 px-5 py-8 lg:space-y-8 lg:py-14">
        <div className="flex flex-col items-center gap-2 text-center">
          <CircleCheck className="size-12 text-brand-600 lg:size-16" aria-hidden />
          <h1 className="text-xl font-bold lg:text-3xl">주문이 접수됐어요</h1>
          <p className="text-sm text-gray-500 lg:text-base">
            꽃집이 확인하면 연락드려요. 배송이 끝나면 사진을 보내드려요.
          </p>
        </div>
        <OrderSummary order={order} />
        <p className="text-xs text-gray-500 lg:text-sm">
          주문번호와 휴대폰 번호로 언제든 주문 조회에서 확인할 수 있어요. (데모: 이 브라우저 탭에서만 유지돼요)
        </p>
      </main>
      <BottomBar className="flex gap-2">
        <Link
          href="/lookup"
          className="flex-1 rounded-xl border border-gray-300 py-3.5 text-center text-base font-semibold text-gray-700"
        >
          주문 조회
        </Link>
        <Link href="/" className="flex-1 rounded-xl bg-brand-600 py-3.5 text-center text-base font-semibold text-white">
          처음으로
        </Link>
      </BottomBar>
    </>
  )
}
