'use client'

import { useEffect, useMemo, useState } from 'react'
import { fetchMyOrders } from '@/lib/api/wreathApi'
import { mergeMemberOrders, useMember } from '@/lib/auth/authStore'
import { useOrders } from '@/lib/draft/draftStore'
import { MOCK_MEMBER } from '@/mocks/member'
import type { Order } from '@/types/wreath'

const byNewest = (a: Order, b: Order) => b.createdAt.localeCompare(a.createdAt)

/**
 * 내 주문. 로그인 전에는 이 브라우저에서 한 주문, 일반 가입 회원은 서버 회원 주문(+ 방금 이 브라우저에서 한 주문).
 * 카카오 간편로그인은 아직 Mock 이라 Mock 회원 주문을 쓴다(카카오 연동 이슈에서 서버로).
 */
export function useMyOrders(): Order[] {
  const member = useMember()
  const orders = useOrders()
  const serverMemberId = member && member.id !== MOCK_MEMBER.id ? member.id : null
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
    if (!member) return orders
    if (!serverMemberId) return mergeMemberOrders(member, orders)
    const fromServer = server?.memberId === serverMemberId ? server.orders : []
    const seen = new Set(fromServer.map((o) => o.orderNo))
    return [...orders.filter((o) => o.memberId === member.id && !seen.has(o.orderNo)), ...fromServer].sort(byNewest)
  }, [member, orders, serverMemberId, server])
}
