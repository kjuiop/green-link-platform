'use client'

import { useEffect, useMemo, useState } from 'react'
import { fetchMyOrders } from '@/lib/api/wreathApi'
import { useMember } from '@/lib/auth/authStore'
import { useOrders } from '@/lib/draft/draftStore'
import type { Order } from '@/types/wreath'

const byNewest = (a: Order, b: Order) => b.createdAt.localeCompare(a.createdAt)

/**
 * 내 주문. 로그인 전에는 이 브라우저에서 한 주문, 회원은 서버 회원 주문(+ 방금 이 브라우저에서 한 주문).
 */
export function useMyOrders(): Order[] {
  const member = useMember()
  const orders = useOrders()
  const serverMemberId = member?.id ?? null
  const [server, setServer] = useState<{ memberId: string; orders: Order[] } | null>(null)

  useEffect(() => {
    if (!serverMemberId) return
    let alive = true
    fetchMyOrders()
      .then((list) => {
        if (alive) setServer({ memberId: serverMemberId, orders: list })
      })
      .catch(() => {})
    return () => {
      alive = false
    }
  }, [serverMemberId])

  return useMemo(() => {
    if (!member || !serverMemberId) return orders
    const fromServer = server?.memberId === serverMemberId ? server.orders : []
    const seen = new Set(fromServer.map((o) => o.orderNo))
    return [...orders.filter((o) => o.memberId === member.id && !seen.has(o.orderNo)), ...fromServer].sort(byNewest)
  }, [member, orders, serverMemberId, server])
}
