'use client'

import Link from 'next/link'
import { Loader2 } from 'lucide-react'
import { StepHeader } from '@/components/Header'
import { useMember } from '@/lib/auth/authStore'
import { useMyPoints } from '@/lib/auth/usePoints'
import { useHydrated } from '@/lib/draft/draftStore'
import { POINT_RATE } from '@/lib/points'
import type { PointItem, PointTransactionType } from '@/types/wreath'

const TYPE_LABEL: Record<PointTransactionType, string> = {
  EARN: '배송 완료 적립',
  USE: '주문에 사용',
  USE_CANCEL: '사용 취소',
  ORDER_EARN: '주문 적립',
  ORDER_EARN_CANCEL: '적립 취소',
  ORDER_EARN_ADJUST: '적립 조정',
  EXPIRE: '소멸',
  ADJUST: '조정',
}

function formatDate(iso: string): string {
  const d = new Date(iso)
  return `${d.getFullYear()}.${String(d.getMonth() + 1).padStart(2, '0')}.${String(d.getDate()).padStart(2, '0')}`
}

function points(n: number): string {
  return `${n.toLocaleString('ko-KR')}P`
}

/** 내 포인트: 잔액, 적립 예정(배송 전 주문), 내역 */
export default function PointsPage() {
  const hydrated = useHydrated()
  const member = useMember()
  const { summary, loading, error } = useMyPoints()

  return (
    <>
      <StepHeader title="내 포인트" backHref="/" />
      <main className="flex-1 space-y-6 px-5 pb-12 pt-6 lg:mx-auto lg:w-full lg:max-w-md lg:pt-12">
        {!hydrated || (member && loading) ? (
          <div className="flex justify-center py-20 text-gray-400">
            <Loader2 className="size-6 animate-spin" aria-label="불러오는 중" />
          </div>
        ) : !member ? (
          <div className="py-16 text-center">
            <p className="text-sm text-gray-600">로그인하면 포인트를 볼 수 있어요.</p>
            <Link href="/login?returnTo=%2Fpoints" className="mt-3 inline-block text-sm font-semibold text-brand-700 underline">
              로그인하기
            </Link>
          </div>
        ) : error || !summary ? (
          <p className="py-16 text-center text-sm text-gray-600">포인트를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.</p>
        ) : (
          <>
            <section className="rounded-2xl bg-gray-50 p-5">
              <p className="text-sm text-gray-600">사용할 수 있는 포인트</p>
              <p className="mt-1 text-3xl font-bold text-gray-900">{points(summary.balance)}</p>
              {summary.pending > 0 && (
                <p className="mt-2 text-sm text-gray-600">
                  적립 예정 <span className="font-semibold text-brand-700">{points(summary.pending)}</span>
                  <span className="text-gray-500"> · 배송이 끝나면 적립돼요</span>
                </p>
              )}
            </section>
            <p className="text-xs leading-relaxed text-gray-500">
              배송이 끝난 주문 금액의 {POINT_RATE * 100}%가 적립돼요. 유효기간은 없고, 탈퇴하면 남은 포인트는 사라져요.
            </p>
            <section>
              <h2 className="text-sm font-bold">내역</h2>
              {summary.items.length === 0 ? (
                <p className="py-10 text-center text-sm text-gray-500">아직 포인트 내역이 없어요.</p>
              ) : (
                <ul className="mt-2 divide-y divide-gray-100">
                  {summary.items.map((item) => (
                    <PointRow key={item.id} item={item} />
                  ))}
                </ul>
              )}
            </section>
          </>
        )}
      </main>
    </>
  )
}

function PointRow({ item }: { item: PointItem }) {
  const plus = item.amount > 0
  return (
    <li className="flex items-start justify-between gap-3 py-3">
      <div className="min-w-0">
        <p className="text-sm font-medium text-gray-900">{TYPE_LABEL[item.type]}</p>
        <p className="mt-0.5 truncate text-xs text-gray-500">
          {formatDate(item.createdAt)}
          {item.orderNo && ` · ${item.orderNo}`}
          {item.reason && ` · ${item.reason}`}
        </p>
      </div>
      <div className="shrink-0 text-right">
        <p className={`text-sm font-semibold ${plus ? 'text-brand-700' : 'text-gray-700'}`}>
          {plus ? '+' : ''}
          {points(item.amount)}
        </p>
        <p className="text-xs text-gray-400">잔액 {points(item.balanceAfter)}</p>
      </div>
    </li>
  )
}
