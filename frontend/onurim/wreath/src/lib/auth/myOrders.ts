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
  return useMyOrdersState().orders
}

/** 내 주문 + 회원 서버 주문을 아직 불러오는 중인지(실패해도 끝난 것으로 본다) */
export function useMyOrdersState(): { orders: Order[]; loading: boolean } {
  const member = useMember()
  const orders = useOrders()
  const serverMemberId = member?.id ?? null
  const [server, setServer] = useState<{ memberId: string; orders: Order[] } | null>(null)
  const [failedFor, setFailedFor] = useState<string | null>(null)

  useEffect(() => {
    if (!serverMemberId) return
    let alive = true
    fetchMyOrders()
      .then((list) => {
        if (alive) setServer({ memberId: serverMemberId, orders: list })
      })
      .catch(() => {
        if (alive) setFailedFor(serverMemberId)
      })
    return () => {
      alive = false
    }
  }, [serverMemberId])

  const merged = useMemo(() => {
    if (!member || !serverMemberId) return orders
    const fromServer = server?.memberId === serverMemberId ? server.orders : []
    const seen = new Set(fromServer.map((o) => o.orderNo))
    return [...orders.filter((o) => o.memberId === member.id && !seen.has(o.orderNo)), ...fromServer].sort(byNewest)
  }, [member, orders, serverMemberId, server])
  const loading = !!serverMemberId && server?.memberId !== serverMemberId && failedFor !== serverMemberId
  return { orders: merged, loading }
}
