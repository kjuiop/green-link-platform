'use client'

import { useState } from 'react'
import { useRouter } from 'next/navigation'
import { ChevronRight } from 'lucide-react'
import { getVendorProduct } from '@/lib/api/wreathApi'
import { useMember } from '@/lib/auth/authStore'
import { useMyOrders } from '@/lib/auth/myOrders'
import { setDraft } from '@/lib/draft/draftStore'
import { emptyEvent } from '@/lib/event'
import { formatPrice } from '@/lib/format'
import type { Order } from '@/types/wreath'

const shortDate = (iso: string) => {
  const d = new Date(iso)
  return `${d.getMonth() + 1}월 ${d.getDate()}일`
}

export function PreviousOrders() {
  const router = useRouter()
  const member = useMember()
  const orders = useMyOrders().slice(0, 3)
  const [pendingNo, setPendingNo] = useState<string | null>(null)
  const [failedNo, setFailedNo] = useState<string | null>(null)

  if (!member || orders.length === 0) return null

  async function reorder(order: Order) {
    if (pendingNo) return
    setPendingNo(order.orderNo)
    setFailedNo(null)
    try {
      const found = await getVendorProduct(order.vendorId, order.productId, order.event.sido, order.event.sigungu)
      if (!found) {
        setFailedNo(order.orderNo)
        return
      }
      setDraft({
        event: { ...emptyEvent('MANUAL'), kind: order.event.kind, sido: order.event.sido, sigungu: order.event.sigungu },
        vendor: found.vendor,
        product: found.product,
        vendorChat: null,
        reorder: true,
      })
      router.push('/confirm')
    } catch {
      setFailedNo(order.orderNo)
    } finally {
      setPendingNo(null)
    }
  }

  return (
    <section aria-label="이전 주문" className="mt-6 lg:mx-auto lg:w-full lg:max-w-xl">
      <h3 className="mb-2 text-sm font-semibold text-gray-700">{member.nickname}님의 이전 주문</h3>
      <ul className="space-y-2">
        {orders.map((order) => (
          <li key={order.orderNo}>
            <button
              type="button"
              onClick={() => void reorder(order)}
              disabled={!!pendingNo}
              className="flex w-full items-center gap-3 rounded-2xl border border-gray-200 px-4 py-3 text-left disabled:opacity-60"
            >
              <span className="min-w-0 flex-1">
                <span className="block truncate text-sm font-medium text-gray-900">
                  {order.vendorName} · {order.productName}
                </span>
                <span className="mt-0.5 block text-xs text-gray-500">
                  {shortDate(order.createdAt)} · {formatPrice(order.amount)} · 같은 곳으로 다시 주문
                </span>
                {failedNo === order.orderNo && (
                  <span role="alert" className="mt-1 block text-xs text-red-600">
                    지금은 이 상품을 주문할 수 없어요.
                  </span>
                )}
              </span>
              <ChevronRight className="size-4 shrink-0 text-gray-400" aria-hidden />
            </button>
          </li>
        ))}
      </ul>
    </section>
  )
}
