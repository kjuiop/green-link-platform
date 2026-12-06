'use client'

import { use, useEffect } from 'react'
import Link from 'next/link'
import { CircleCheck, Coins, Loader2 } from 'lucide-react'
import { KakaoLoginButton } from '@/components/auth/KakaoLoginButton'
import { BottomBar } from '@/components/BottomBar'
import { OrderSummary } from '@/components/OrderSummary'
import { attachOrderToMember } from '@/lib/api/wreathApi'
import { useMember } from '@/lib/auth/authStore'
import { useMyOrdersState } from '@/lib/auth/myOrders'
import { resetDraft, useHydrated, useOrders } from '@/lib/draft/draftStore'
import { calcPoints, POINT_RATE } from '@/lib/points'
import type { Order } from '@/types/wreath'

export default function DonePage({ params }: { params: Promise<{ orderNo: string }> }) {
  const { orderNo } = use(params)
  const hydrated = useHydrated()
  const local = useOrders().find((o) => o.orderNo === orderNo)
  const member = useMember()
  // 이 탭 사본이 없으면(새 탭·다른 기기) 회원은 서버 회원 주문에서 찾는다
  const mine = useMyOrdersState()
  const order = local ?? mine.orders.find((o) => o.orderNo === orderNo)
  const pendingPoints = order ? expectedPoints(order, !!member) : null
  // 결제 기한은 결제 화면에서 보여 주고 확인한다
  const awaitingPayment = order?.status === 'PAYMENT_PENDING'

  // 이 화면에서 로그인하고 돌아오면 방금 한 주문을 회원 주문으로 표시한다(포인트 적립 안내)
  useEffect(() => {
    if (member && local && local.memberId !== member.id) attachOrderToMember(local.orderNo, member)
  }, [member, local])

  useEffect(() => {
    resetDraft()
  }, [])

  if (!hydrated || (!local && mine.loading)) {
    return (
      <div className="flex flex-1 items-center justify-center py-20 text-gray-400">
        <Loader2 className="size-6 animate-spin" aria-label="불러오는 중" />
      </div>
    )
  }

  if (!order) {
    return (
      <main className="flex flex-1 flex-col items-center justify-center gap-3 px-5 py-20 text-center">
        <p className="text-sm text-gray-600">
          이 화면에서는 주문을 찾지 못했어요.
          <br />
          주문번호와 휴대폰 번호로 조회해 주세요.
        </p>
        <Link href={`/lookup?orderNo=${encodeURIComponent(orderNo)}`} className="text-sm font-semibold text-brand-700">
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
          <h1 className="text-xl font-bold lg:text-3xl">{awaitingPayment ? '결제를 기다리고 있어요' : '결제가 완료됐어요'}</h1>
          <p className="text-sm text-gray-500 lg:text-base">
            {awaitingPayment
              ? '결제하면 꽃집에 바로 전달돼요. 결제 기한이 지나면 주문이 취소돼요.'
              : '꽃집에 주문을 전달하고 있어요. 배송이 끝나면 보내는 분 휴대폰으로 사진을 보내드려요.'}
          </p>
        </div>
        <OrderSummary order={order} />
        {awaitingPayment && (
          <Link
            href={`/pay/${encodeURIComponent(order.orderNo)}`}
            className="flex w-full items-center justify-center rounded-xl bg-brand-600 py-3.5 text-base font-semibold text-white"
          >
            결제하기
          </Link>
        )}
        {pendingPoints !== null && (
          <p className="flex items-center gap-2 rounded-2xl bg-gray-50 p-4 text-sm text-gray-700 lg:text-base">
            <Coins className="size-4 shrink-0 text-gray-500" aria-hidden />
            배송이 끝나면 포인트 {pendingPoints.toLocaleString('ko-KR')}P가 적립돼요.
          </p>
        )}
        {!member && (
          <section className="rounded-2xl border border-gray-200 bg-white p-4 lg:p-5">
            <h2 className="text-sm font-bold lg:text-base">회원이면 이 주문도 포인트가 적립돼요</h2>
            <p className="mt-1 text-sm text-gray-600">
              보내는 분 휴대폰 번호로 가입하면 배송이 끝난 뒤 {calcPoints(order.amount).toLocaleString('ko-KR')}P({POINT_RATE * 100}%)가
              적립되고, 다음 주문부터는 보내는 분 정보가 자동으로 채워져요.
            </p>
            <KakaoLoginButton className="mt-3 w-full" />
          </section>
        )}
        <p className="text-xs text-gray-500 lg:text-sm">
          주문번호와 휴대폰 번호로 언제든 주문 조회에서 확인할 수 있어요.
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

/** 회원 주문이고 아직 적립 전(결제 대기·결제·발주, 배송 완료·확인 중 아님)이면 적립 예정 포인트 */
function expectedPoints(order: Order, signedIn: boolean): number | null {
  if (!signedIn) return null
  if (order.earnedPoints !== undefined) return order.earnedPoints
  const open = order.status === 'PAYMENT_PENDING' || order.status === 'PAID' || order.status === 'ORDERED'
  const finished = order.progress === 'DELIVERED' || order.progress === 'CHECKING' || order.progress === 'EXPIRED'
  return open && !finished ? calcPoints(order.amount) : null
}
