'use client'

import { useEffect, useState } from 'react'
import { fetchOrderPoints } from '@/lib/api/pointApi'
import { sourceText, type OrderPoints } from '@/types/point'

const p = (n: number) => `${n.toLocaleString('ko-KR')}P`

/**
 * 주문 포인트(#1207) — 예상 적립(줄별 적용률)과 실제 적립 순합계.
 * 전액 입금되면 적립, 취소·입금 해제면 환수, 금액이 바뀌면 차액 조정된다(서버가 자동으로).
 */
export function OrderPointSection({ brandId, orderId, version, cancelled }: {
  brandId: number
  orderId: number
  version: number
  /** 취소된 주문은 예상 적립 대신 '취소' 로 */
  cancelled: boolean
}) {
  const [data, setData] = useState<OrderPoints | null>(null)
  const [error, setError] = useState('')
  const [tick, setTick] = useState(0)

  useEffect(() => {
    let cancelled = false
    fetchOrderPoints(brandId, orderId)
      .then((d) => {
        if (cancelled) return
        setData(d)
        setError('')
      })
      .catch((e) => !cancelled && setError(e instanceof Error ? e.message : '포인트를 불러오지 못했습니다.'))
    return () => {
      cancelled = true
    }
  }, [brandId, orderId, version, tick])

  if (error) return <p className="mt-3 text-xs text-red-600">{error}</p>
  if (!data) return null
  if (!data.eligible) {
    return (
      <p className="mt-3 text-xs text-gray-400">
        포인트: 고객이 연결되지 않은 주문(또는 AI flower 주문)이라 적립률 적립 대상이 아니에요.
      </p>
    )
  }

  return (
    <section aria-label="포인트" className="mt-3 rounded-md border border-gray-200 p-3 text-sm">
      <div className="flex items-baseline justify-between gap-2">
        <p className="font-medium">포인트</p>
        <button type="button" className="text-xs text-gray-500 hover:underline" onClick={() => setTick((t) => t + 1)}>
          새로고침
        </button>
      </div>
      <div className="mt-1 flex flex-wrap items-baseline gap-x-3 text-xs text-gray-600">
        <span>
          예상 적립{' '}
          {cancelled ? (
            <b className="text-sm text-gray-400">0P (주문 취소)</b>
          ) : (
            <b className="text-sm text-gray-900">{p(data.plan.expectedPoints)}</b>
          )}
        </span>
        <span>
          적립됨 <b className={`text-sm ${data.earned > 0 ? 'text-green-700' : 'text-gray-900'}`}>{p(data.earned)}</b>
        </span>
        {!data.customerRateSet && <span className="text-amber-700">고객·브랜드 기본 적립률 미설정(0%로 계산)</span>}
      </div>
      {data.plan.lines.length > 0 && (
        <ul className="mt-2 space-y-0.5 text-xs text-gray-500">
          {data.plan.lines.map((l, i) => (
            <li key={i} className="flex justify-between gap-2">
              <span className="min-w-0 truncate">
                {l.name} · 기준 {l.baseAmount.toLocaleString('ko-KR')}원 · {sourceText(l.source, l.rate)}
              </span>
              <span className="shrink-0">{p(l.points)}</span>
            </li>
          ))}
        </ul>
      )}
      <p className="mt-2 text-xs text-gray-400">전액 입금되면 적립되고, 주문 취소·입금 해제 때 환수돼요.</p>
    </section>
  )
}
