import { useMemo, useSyncExternalStore } from 'react'
import { createSessionStore } from '@/lib/sessionStore'
import { useOrders } from '@/lib/draft/draftStore'
import { MOCK_MEMBER_ORDERS, MOCK_POINT_BALANCE } from '@/mocks/member'
import type { Member, Order } from '@/types/wreath'

export const authStore = createSessionStore<Member | null>('wreath.auth.v1', null)

export function useMember(): Member | null {
  return useSyncExternalStore(authStore.subscribe, authStore.getSnapshot, authStore.getServerSnapshot)
}

export function logout() {
  authStore.reset()
}

export function updateMember(patch: Partial<Member>) {
  const current = authStore.getSnapshot()
  if (current) authStore.set({ ...current, ...patch })
}

export function mergeMemberOrders(member: Member, sessionOrders: Order[]): Order[] {
  return [...sessionOrders.filter((o) => o.memberId === member.id), ...MOCK_MEMBER_ORDERS].sort((a, b) =>
    b.createdAt.localeCompare(a.createdAt),
  )
}

export function sumEarned(member: Member, sessionOrders: Order[]): number {
  return MOCK_POINT_BALANCE + sessionOrders.filter((o) => o.memberId === member.id).reduce((sum, o) => sum + (o.earnedPoints ?? 0), 0)
}

export function useMyOrders(): Order[] {
  const member = useMember()
  const orders = useOrders()
  return useMemo(() => (member ? mergeMemberOrders(member, orders) : []), [member, orders])
}

export function usePointBalance(): number {
  const member = useMember()
  const orders = useOrders()
  return member ? sumEarned(member, orders) : 0
}
