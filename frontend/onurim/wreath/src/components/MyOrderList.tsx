'use client'

import { useState } from 'react'
import { OrderSummary } from '@/components/OrderSummary'
import { useMember, useMyOrders } from '@/lib/auth/authStore'
import { formatCreatedAt, formatPrice } from '@/lib/format'

export function MyOrderList() {
  const member = useMember()
  const orders = useMyOrders()
  const [openNo, setOpenNo] = useState<string | null>(null)

  if (!member) return null

  return (
    <section aria-label="내 주문" className="space-y-2">
      <h2 className="text-sm font-semibold text-gray-700 lg:text-base">{member.nickname}님의 주문</h2>
      <ul className="space-y-2">
        {orders.map((order) => {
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
