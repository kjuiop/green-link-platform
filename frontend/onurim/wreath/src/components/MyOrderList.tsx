'use client'

import { useEffect, useState } from 'react'
import { OrderSummary, orderStatusText } from '@/components/OrderSummary'
import { lookupOrder } from '@/lib/api/wreathApi'
import { useMember, useMyOrders } from '@/lib/auth/authStore'
import { formatCreatedAt, formatPrice } from '@/lib/format'
import type { Order } from '@/types/wreath'

/**
 * 목록을 열 때 최신 진행 상태를 다시 묻는 최근 주문 수와 재사용 시간.
 * 주문 조회 API 는 IP당 시간당 30회라(장례식장 와이파이처럼 IP 공유), 확인 결과를 10분간 이 탭에 저장해 다시 묻지 않는다.
 */
const REFRESH_LIMIT = 3
const CACHE_TTL_MS = 10 * 60 * 1000
const CACHE_KEY = 'wreath.orderProgress.v1'

type Cached = Record<string, { at: number; order: Order }>

function readCache(): Cached {
  try {
    return JSON.parse(sessionStorage.getItem(CACHE_KEY) ?? '{}') as Cached
  } catch {
    return {}
  }
}

function writeCache(cache: Cached) {
  try {
    sessionStorage.setItem(CACHE_KEY, JSON.stringify(cache))
  } catch {
    // 저장 못 해도 화면은 그대로
  }
}

function refreshable(order: Order): boolean {
  return order.orderNo.startsWith('S-') && !!order.form.senderPhone
}

export function MyOrderList() {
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
    const cache = readCache()
    const now = Date.now()
    const keys = refreshKey.split(',')
    const fresh = Object.fromEntries(
      keys.filter((no) => cache[no] && now - cache[no].at < CACHE_TTL_MS).map((no) => [no, cache[no].order]),
    )
    const targets = orders.filter((o) => keys.includes(o.orderNo) && !fresh[o.orderNo])
    // 저장된 결과만 있어도 비동기로 한 번에 반영한다(대상이 없으면 바로 끝남)
    Promise.allSettled(targets.map((o) => lookupOrder(o.orderNo, o.form.senderPhone))).then((results) => {
      if (!alive) return
      const next: Record<string, Order> = { ...fresh }
      const updated = readCache()
      results.forEach((r, i) => {
        if (r.status === 'fulfilled' && r.value) {
          next[targets[i].orderNo] = r.value
          updated[targets[i].orderNo] = { at: Date.now(), order: r.value }
        }
      })
      writeCache(updated)
      setLatest(next)
    })
    return () => {
      alive = false
    }
    // refreshKey 가 바뀔 때만 다시 묻는다(orders 배열은 렌더마다 새로 만들어질 수 있음)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [refreshKey])

  if (orders.length === 0) return null

  /** 브라우저 사본(연락처·상품)에 서버의 최신 상태·진행만 덮는다 */
  const withLatest = (order: Order): Order => {
    const fresh = latest[order.orderNo]
    return fresh
      ? { ...order, status: fresh.status, progress: fresh.progress, acceptedAt: fresh.acceptedAt, completedAt: fresh.completedAt }
      : order
  }

  return (
    <section aria-label="내 주문" className="space-y-2">
      <h2 className="text-sm font-semibold text-gray-700 lg:text-base">
        {member ? `${member.nickname}님의 주문` : '이 기기에서 한 주문'}
      </h2>
      <ul className="space-y-2">
        {orders.map((raw) => {
          const order = withLatest(raw)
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
