'use client'

import { useEffect, useState } from 'react'
import { OrderSummary, orderStatusText } from '@/components/OrderSummary'
import { useMember } from '@/lib/auth/authStore'
import { useMyOrders } from '@/lib/auth/myOrders'
import { formatCreatedAt, formatPrice } from '@/lib/format'
import { lookupWithCache, mergeLatest, refreshable } from '@/lib/orderProgress'
import type { Order } from '@/types/wreath'

/** 목록을 열 때 최신 진행 상태를 다시 묻는 최근 주문 수(조회 결과는 lib/orderProgress 가 10분 저장) */
const REFRESH_LIMIT = 3

/** fresh: 이 화면에서 방금 번호로 조회한 주문 — 목록에 같은 주문이 있으면 그 상태를 바로 보여 준다 */
export function MyOrderList({ fresh }: { fresh?: Order | null }) {
  const member = useMember()
  const orders = useMyOrders()
  const [openNo, setOpenNo] = useState<string | null>(null)
  const [latest, setLatest] = useState<Record<string, Order>>({})

  const refreshKey = orders
    .filter(refreshable)
    .slice(0, REFRESH_LIMIT)
    .map((o) => o.orderNo)
    .join(',')

  useEffect(() => {
    if (!refreshKey) return
    let alive = true
    const keys = refreshKey.split(',')
    const targets = orders.filter((o) => keys.includes(o.orderNo))
    Promise.allSettled(targets.map((o) => lookupWithCache(o.orderNo, o.form.senderPhone))).then((results) => {
      if (!alive) return
      const next: Record<string, Order> = {}
      results.forEach((r, i) => {
        if (r.status === 'fulfilled' && r.value) next[targets[i].orderNo] = r.value
      })
      setLatest(next)
    })
    return () => {
      alive = false
    }
    // refreshKey 가 바뀔 때만 다시 묻는다(orders 배열은 렌더마다 새로 만들어질 수 있음)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [refreshKey])

  if (orders.length === 0) return null

  return (
    <section aria-label="내 주문" className="space-y-2">
      <h2 className="text-sm font-semibold text-gray-700 lg:text-base">
        {member ? `${member.nickname}님의 주문` : '이 기기에서 한 주문'}
      </h2>
      <ul className="space-y-2">
        {orders.map((raw) => {
          const order = mergeLatest(raw, fresh?.orderNo === raw.orderNo ? fresh : latest[raw.orderNo])
          const open = openNo === order.orderNo
          return (
            <li key={order.orderNo}>
              <button
                type="button"
                aria-expanded={open}
                onClick={() => setOpenNo(open ? null : order.orderNo)}
                className="w-full rounded-2xl border border-gray-200 px-4 py-3 text-left"
              >
                <span className="block truncate text-sm font-medium text-gray-900">
                  {order.vendorName} · {order.productName}
                </span>
                <span className="mt-0.5 block text-xs font-medium text-brand-700">{orderStatusText(order)}</span>
                <span className="mt-0.5 block text-xs text-gray-500">
                  {order.orderNo} · {formatCreatedAt(order.createdAt)} · {formatPrice(order.amount)}
                </span>
              </button>
              {open && (
                <div className="mt-2">
                  <OrderSummary order={order} />
                </div>
              )}
            </li>
          )
        })}
      </ul>
    </section>
  )
}
